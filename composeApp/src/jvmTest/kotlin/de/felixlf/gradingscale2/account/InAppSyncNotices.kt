package de.felixlf.gradingscale2.account

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A stored list of notices for the whole app. */
internal class InAppSyncNotices(vararg initial: SyncNotice) : SyncNotices {
    private val notices = MutableStateFlow(initial.toList().toImmutableList())

    /** What was confirmed, in order. */
    val seen = mutableListOf<Set<Long>>()

    fun add(notice: SyncNotice) = notices.update { (listOf(notice) + it).toImmutableList() }

    override fun observe() = notices

    override suspend fun markSeen(ids: Set<Long>): Option<Unit> {
        seen += ids
        return Some(Unit)
    }

    override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> = error("not used")

    override suspend fun tryAgain(key: RowKey): Option<Unit> = Some(Unit)
}
