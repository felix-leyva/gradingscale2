package de.felixlf.gradingscale2.entities.features.account.setup

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

internal class FirstSyncNoticeUIModelImpl(
    override val scope: CoroutineScope,
    accounts: AccountService,
    setup: SyncSetup,
    sync: SyncService,
    private val server: SyncServer,
    private val localData: LocalDataDao,
    private val hasOnlyUntouchedExample: HasOnlyUntouchedExampleUseCase,
) : FirstSyncNoticeUIModel {
    private val shown = MutableStateFlow(0)

    override val uiState: StateFlow<FirstSyncNotice> =
        combine(accounts.session, setup.state, sync.hasPauseCard(), shown) { session, state, hasPauseCard, _ ->
            notice(session, state, hasPauseCard)
        }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), FirstSyncNotice.None)

    override fun sendCommand(command: FirstSyncNoticeCommand) {
        when (command) {
            FirstSyncNoticeCommand.Shown -> shown.update { it + 1 }
        }
    }

    private suspend fun notice(session: AccountSession, state: SyncSetupState, hasPauseCard: Boolean): FirstSyncNotice = when {
        state is SyncSetupState.SettingUp -> if (hasPauseCard) FirstSyncNotice.None else getting(state.progress)
        session is AccountSession.SignedOut && server.isConfigured && hasNothing() -> FirstSyncNotice.SignInOffer
        else -> FirstSyncNotice.None
    }

    private fun getting(progress: FirstSyncProgress): FirstSyncNotice {
        val totals = progress.parts.map { it.total }
        val total = if (totals.any { it == null }) null else totals.filterNotNull().sum()
        val isDownload = progress.direction == SetupDirection.Download
        return if (isDownload || total == null) {
            FirstSyncNotice.Getting(done = total?.let { progress.parts.sumOf { part -> part.done } }, total = total, isDownload)
        } else {
            FirstSyncNotice.None
        }
    }

    /** Unreadable data counts as data: a wrong offer would call a device with work new. */
    private suspend fun hasNothing(): Boolean = localData.getOverview().map {
        it.syncedUid == null && it.classes == 0 && it.students == 0 && it.evaluations == 0 && it.hasNoOwnRubric()
    }.getOrElse { false }

    /** The number is that of the tables, so a damaged rubric beside the example is not overlooked. */
    private suspend fun LocalDataOverview.hasNoOwnRubric(): Boolean = rubrics == 0 || (rubrics == 1 && hasOnlyUntouchedExample())
}
