package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.features.account.signin.needsConfirmation
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** "Last synced a minute ago" and the devices' times move while the panel is open. */
private val TIME_STEP = 15.seconds

internal class AccountPanelUIModelImpl(
    override val scope: CoroutineScope,
    private val accountService: AccountService,
    deletionServer: AccountDeletionServer,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
    private val sync: SyncService,
    setup: SyncSetup,
    notices: SyncNotices,
    devices: AccountDevices,
    private val lookups: PanelLookups,
    signOutOffer: SignOutOffer,
    signOutOfDevice: SignOutOfDeviceUseCase,
    askWhetherAccountIsGone: AskWhetherAccountIsGoneUseCase,
    private val clock: Clock,
) : AccountPanelUIModel {
    override val events: Channel<AccountPanelUIEvent> = Channel(Channel.BUFFERED)
    private val syncNowRun = SyncNowRun(sync, setup)
    private val local = MutableStateFlow(PanelLocal())
    private val deletionRecord = deletionDao.getOpenDeletion(localData).catch { emit(null) }
    private val contents = PanelContents(accountService.session, setup.state, notices, devices, localData)

    private val signOutRun = PanelSignOutRun(
        scope = scope,
        local = local,
        session = accountService.session,
        offer = signOutOffer,
        signOutOfDevice = signOutOfDevice,
        askWhetherAccountIsGone = askWhetherAccountIsGone,
        askToLeaveScreens = { events.trySend(AccountPanelUIEvent.LeaveScreens) },
        onSignedOut = { leave(AccountPanelUIEvent.Finished) },
        openDeletion = { leave(AccountPanelUIEvent.OpenDeletion) },
        onEnded = { leaveIfGone(accountService.session.value) },
    )

    /** The first session which is not [AccountSession.Restoring]: the panel is about it. */
    private var openedFor: AccountSession = AccountSession.Restoring
    private var isLeft = false

    override val uiState: StateFlow<AccountPanelUIState> = combine(
        combine(accountService.session, deletionRecord, ::Pair),
        combine(sync.status, sync.activity, setup.state, ::PanelSync),
        contents.observe(),
        local,
        ticks(),
    ) { (session, deletion), syncState, content, localState, now ->
        panelStateOf(session, deletion, syncState, content, localState, now, deletionServer.isConfigured)
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), AccountPanelUIState())

    init {
        scope.launch { follow() }
    }

    override fun sendCommand(command: AccountPanelCommand) {
        if (!local.value.isShown || isLeft) return
        when (command) {
            AccountPanelCommand.SyncNow -> syncNow()
            AccountPanelCommand.AskSignOut -> signOutRun.ask()
            is AccountPanelCommand.ChooseLocalData -> signOutRun.choose(command.removes)
            AccountPanelCommand.StaySignedIn -> signOutRun.staySignedIn()
            AccountPanelCommand.SignOut -> signOutRun.signOut()
            AccountPanelCommand.SignOutAndKeep -> signOutRun.signOutAndKeep()
            is AccountPanelCommand.SignOutAndLose -> signOutRun.signOutAndLose(command.loss)
            AccountPanelCommand.Close -> signOutRun.close()
            AccountPanelCommand.ScreensLeft -> signOutRun.onScreensLeft(isWindowOpen = true)
            AccountPanelCommand.MayBeClosing -> signOutRun.onScreensLeft(isWindowOpen = false)
            AccountPanelCommand.Dismissed -> signOutRun.onDismissed()
        }
    }

    /** A restart brings the panel back before the session: deciding then would send a signed-in teacher to sign in. */
    private suspend fun follow() {
        open(accountService.session.first { it != AccountSession.Restoring })
        accountService.session.collect(::leaveIfGone)
    }

    /** Where the sign-in window belongs, it opens instead, as before the panel. */
    private suspend fun open(session: AccountSession) {
        openedFor = session
        val account = session.knownAccount
        val deletion = deletionRecord.first()
        // Not for another account, which may be used on while the question about the earlier one waits.
        if (deletion?.isDeletedElsewhere == true && (session.knownUid == null || session.knownUid == deletion.uid)) {
            return leave(AccountPanelUIEvent.OpenDeletion)
        }
        val isForSignIn = when (session) {
            AccountSession.Restoring, AccountSession.SignedOut -> true
            is AccountSession.SignedIn -> session.account.needsConfirmation()
            is AccountSession.SignInExpired -> false
        }
        if (isForSignIn || account != null && deletion?.uid == account.uid) {
            leave(AccountPanelUIEvent.OpenSignIn)
            return
        }
        local.update { it.copy(isShown = true) }
        if (session is AccountSession.SignedIn) askServer(session.account.uid)
    }

    /** What had no answer offline is asked again once the server can be reached. */
    private fun askServer(uid: String) {
        // Another device can be new, and the server tells nobody about that before the next round.
        sync.syncNow()
        scope.launch {
            sync.status.map { it.phase == SyncPhase.Offline }.distinctUntilChanged().filterNot { it }.collect { askForValues(uid) }
        }
        scope.launch { if (lookups.isDeletionUnfinished()) local.update { it.copy(isDeletionFound = true) } }
    }

    private fun askForValues(uid: String) {
        if (local.value.sharedCount == null) {
            scope.launch { lookups.sharedCount(uid)?.let { count -> local.update { it.copy(sharedCount = count) } } }
        }
        if (local.value.signInMethods.isEmpty()) {
            scope.launch { lookups.signInMethods()?.let { methods -> local.update { it.copy(signInMethods = methods) } } }
        }
    }

    /** A sign-out from here ends by itself, after the whole call. */
    private fun leaveIfGone(session: AccountSession) {
        if (session == AccountSession.Restoring || signOutRun.isUnanswered) return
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

    private fun ticks() = flow {
        while (true) {
            emit(clock.now())
            delay(TIME_STEP)
        }
    }
}
