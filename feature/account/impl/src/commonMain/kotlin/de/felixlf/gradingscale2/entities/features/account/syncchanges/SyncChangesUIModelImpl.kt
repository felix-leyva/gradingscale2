package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The list "What sync changed". A write which fails leaves the list as it was, so the entry simply stays. Writes go on when
 * the window closes right after the tap.
 */
internal class SyncChangesUIModelImpl(
    override val scope: CoroutineScope,
    private val syncNotices: SyncNotices,
    syncService: SyncService,
) : SyncChangesUIModel {
    private val reportNotOpened = MutableStateFlow<RowKey?>(null)

    private val isSynced = syncService.status.map { it.phase == SyncPhase.Synced }.distinctUntilChanged()

    override val uiState: StateFlow<SyncChangesUIState> =
        combine(syncNotices.observe(), isSynced, reportNotOpened) { notices, synced, notOpened ->
            SyncChangesUIState(
                isLoaded = true,
                changes = notices.toSyncChanges(),
                isAllElseSynced = synced && notices.count { it is SyncNotice.NotAccepted } <= 1,
                reportNotOpened = notOpened,
            )
        }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SyncChangesUIState())

    override fun sendCommand(command: SyncChangesCommand) {
        when (command) {
            is SyncChangesCommand.Confirm -> write { syncNotices.markSeen(command.ids) }
            is SyncChangesCommand.TryAgain -> write { syncNotices.tryAgain(command.key) }
            is SyncChangesCommand.DeleteGrades -> write { syncNotices.deleteSetAsideGrades(command.noticeId, command.grades) }
            is SyncChangesCommand.ReportNotOpened -> reportNotOpened.value = command.key
        }
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { withContext(NonCancellable) { block() } }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
