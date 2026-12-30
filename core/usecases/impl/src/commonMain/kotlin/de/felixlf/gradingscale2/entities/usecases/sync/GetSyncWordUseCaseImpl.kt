package de.felixlf.gradingscale2.entities.usecases.sync

import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import io.github.aakira.napier.Napier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * [notices] is lazy: the rubric screens ask for this in every build, and a build without sync, whose phase is always
 * [SyncPhase.Off], must not read the sync tables.
 */
internal class GetSyncWordUseCaseImpl(
    private val sync: SyncService,
    private val notices: Lazy<SyncNotices>,
) : GetSyncWordUseCase {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun invoke(): Flow<SyncWord> = sync.status
        .map { it.phase != SyncPhase.Off }
        .distinctUntilChanged()
        .flatMapLatest { syncs -> if (syncs) words() else flowOf(SyncWord.Unsaid) }
        .distinctUntilChanged()

    private fun words(): Flow<SyncWord> = combine(sync.status, hasRefusedRow(), ::wordOf)
        .catch {
            Napier.w(it) { "What sync did not accept cannot be read" }
            emit(SyncWord.Unsaid)
        }

    private fun hasRefusedRow(): Flow<Boolean> =
        notices.value.observe().map { list -> list.any { it is SyncNotice.NotAccepted } }.distinctUntilChanged()

    private fun wordOf(status: SyncStatus, hasRefusedRow: Boolean): SyncWord = when (status.phase) {
        SyncPhase.Off, SyncPhase.Syncing -> SyncWord.Unsaid
        SyncPhase.Synced -> if (hasRefusedRow) SyncWord.Unsaid else SyncWord.Synced
        SyncPhase.Offline, is SyncPhase.Paused -> SyncWord.OnlyHere(status.waitingChanges)
    }
}
