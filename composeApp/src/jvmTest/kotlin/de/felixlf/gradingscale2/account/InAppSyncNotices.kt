package de.felixlf.gradingscale2.account

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow

/** A stored list of notices for the whole app. */
internal class InAppSyncNotices(vararg initial: SyncNotice) : SyncNotices {
    private val notices = MutableStateFlow(initial.toList().toImmutableList())

    override fun observe() = notices

    override suspend fun markSeen(ids: Set<Long>): Option<Unit> = Some(Unit)

    override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> = error("not used")

    override suspend fun tryAgain(key: RowKey): Option<Unit> = Some(Unit)
}
