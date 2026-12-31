package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

/** The stored list, which behaves as the database does for "OK" and "Try again". */
internal class FakeSyncNotices(vararg initial: SyncNotice) : SyncNotices {
    val notices = MutableStateFlow(initial.toList().toImmutableList())
    val confirmed = mutableListOf<Set<Long>>()
    val retried = mutableListOf<RowKey>()
    val deleted = mutableListOf<Pair<Long, Set<RowKey>>>()

    /** Writes answer None and change nothing. */
    var fails = false

    /** A write waits for it: a slow phone. */
    var gate: CompletableDeferred<Unit>? = null

    var observers = 0
        private set

    override fun observe(): Flow<ImmutableList<SyncNotice>> = notices.onStart { observers++ }

    override suspend fun markSeen(ids: Set<Long>): Option<Unit> {
        gate?.await()
        if (fails) return None
        confirmed += ids
        notices.update { list -> list.mapNotNull { it.afterOk(ids) }.toImmutableList() }
        return Some(Unit)
    }

    /** As the database: None for an id which no list has any more, and the notice goes with its last grade. */
    override suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit> {
        gate?.await()
        val isListed = notices.value.any { it is SyncNotice.GradesSetAside && it.id == noticeId }
        if (fails || !isListed) return None
        deleted += noticeId to grades
        notices.update { list -> list.mapNotNull { it.without(noticeId, grades) }.toImmutableList() }
        return Some(Unit)
    }

    private fun SyncNotice.without(noticeId: Long, keys: Set<RowKey>): SyncNotice? {
        if (this !is SyncNotice.GradesSetAside || id != noticeId) return this
        val left = grades.filterNot { it.grade.key in keys }.toImmutableList()
        return if (left.isEmpty()) null else SyncNotice.GradesSetAside(id, subject, device, rubricName, left, isSeen)
    }

    override suspend fun tryAgain(key: RowKey): Option<Unit> {
        gate?.await()
        if (fails) return None
        retried += key
        notices.update { list -> list.filterNot { it is SyncNotice.NotAccepted && it.subject == key }.toImmutableList() }
        return Some(Unit)
    }

    private fun SyncNotice.afterOk(ids: Set<Long>): SyncNotice? = when (this) {
        is SyncNotice.GradesSetAside -> if (id in ids) SyncNotice.GradesSetAside(id, subject, device, rubricName, grades, true) else this
        is SyncNotice.DeletedElsewhere -> takeUnless { id in ids }
        is SyncNotice.ClassIsBack -> takeUnless { id in ids }
        is SyncNotice.RubricIsBack -> takeUnless { id in ids }
        is SyncNotice.RubricCombined -> takeUnless { id in ids }
        is SyncNotice.LevelsGone -> takeUnless { id in ids }
        is SyncNotice.ScaleGone -> takeUnless { id in ids }
        is SyncNotice.NotAccepted -> this
    }
}
