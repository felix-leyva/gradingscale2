package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.features.account.signin.needsConfirmation
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** "Last synced a minute ago" and the devices' times move while the panel is open. */
private val TIME_STEP = 15.seconds

internal class AccountPanelUIModelImpl(
    override val scope: CoroutineScope,
    private val accountService: AccountService,
    deletionServer: AccountDeletionServer,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
    sync: SyncService,
    setup: SyncSetup,
    notices: SyncNotices,
    devices: AccountDevices,
    private val lookups: PanelLookups,
    private val signOutOfDevice: SignOutOfDeviceUseCase,
    private val clock: Clock,
) : AccountPanelUIModel {
    override val events: Channel<AccountPanelUIEvent> = Channel(Channel.BUFFERED)
    private val syncNowRun = SyncNowRun(sync, setup)
    private val local = MutableStateFlow(PanelLocal())
    private val deletionRecord = deletionDao.getOpenDeletion(localData).catch { emit(null) }
    private val openedFor = accountService.session.value
    private var isLeft = false

    override val uiState: StateFlow<AccountPanelUIState> = combine(
        combine(accountService.session, deletionRecord, ::Pair),
        combine(sync.status, sync.activity, setup.state, ::PanelSync),
        combine(changesOf(notices), devices.observe().catch { emit(AccountDeviceList.Empty) }, ::PanelContent),
        local,
        ticks(),
    ) { (session, deletion), syncState, content, localState, now ->
        panelStateOf(session, deletion, syncState, content, localState, now, deletionServer.isConfigured)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), AccountPanelUIState())

    init {
        scope.launch { open() }
        scope.launch { accountService.session.collect(::leaveIfGone) }
    }

    override fun sendCommand(command: AccountPanelCommand) {
        if (!local.value.isShown || isLeft) return
        when (command) {
            AccountPanelCommand.SyncNow -> syncNow()
            AccountPanelCommand.AskSignOut -> local.update { it.copy(signOut = it.signOut ?: PanelSignOut()) }
            AccountPanelCommand.StaySignedIn -> local.update { it.copy(signOut = it.signOut?.takeIf(PanelSignOut::isRunning)) }
            AccountPanelCommand.SignOut -> signOut()
        }
    }

    /** Where the sign-in window belongs, it opens instead, as before the panel. */
    private suspend fun open() {
        val account = openedFor.knownAccount
        val isForSignIn = when (openedFor) {
            AccountSession.Restoring, AccountSession.SignedOut -> true
            is AccountSession.SignedIn -> openedFor.account.needsConfirmation()
            is AccountSession.SignInExpired -> false
        }
        if (isForSignIn || account != null && deletionRecord.first()?.uid == account.uid) {
            leave(AccountPanelUIEvent.OpenSignIn)
            return
        }
        local.update { it.copy(isShown = true) }
        // The session can have ended while the record was read.
        leaveIfGone(accountService.session.value)
        if (openedFor is AccountSession.SignedIn) askServer(openedFor.account.uid)
    }

    private fun askServer(uid: String) {
        scope.launch { lookups.sharedCount(uid)?.let { count -> local.update { it.copy(sharedCount = count) } } }
        scope.launch { lookups.signInMethods()?.let { methods -> local.update { it.copy(signInMethods = methods) } } }
        scope.launch { if (lookups.isDeletionUnfinished()) local.update { it.copy(isDeletionFound = true) } }
    }

    /** A sign-out from here ends by itself, after the whole call. */
    private fun leaveIfGone(session: AccountSession) {
        if (session == AccountSession.Restoring || local.value.signOut?.isRunning == true) return
        val isOther = session == AccountSession.SignedOut || session.knownUid.let { it != null && it != openedFor.knownUid }
        if (isOther && local.value.isShown) leave(AccountPanelUIEvent.Finished)
    }

    private fun leave(event: AccountPanelUIEvent) {
        if (isLeft) return
        isLeft = true
        events.trySend(event)
    }

    private fun syncNow() {
        if (local.value.isSyncing) return
        local.update { it.copy(isSyncing = true) }
        scope.launch {
            syncNowRun()
            local.update { it.copy(isSyncing = false) }
        }
    }

    private fun signOut() {
        if (local.value.signOut?.isRunning != false) return
        local.update { it.copy(signOut = PanelSignOut(isRunning = true)) }
        scope.launch {
            signOutOfDevice(SignOutData.Keep).fold(
                ifLeft = { local.update { it.copy(signOut = PanelSignOut(hasFailed = true)) } },
                ifRight = { leave(AccountPanelUIEvent.Finished) },
            )
        }
    }

    private fun changesOf(notices: SyncNotices): Flow<List<SyncChange>?> = notices.observe()
        .map<_, List<SyncChange>?> { it.toSyncChanges() }
        .catch { emit(null) }

    private fun ticks() = flow {
        while (true) {
            emit(clock.now())
            delay(TIME_STEP)
        }
    }
}
