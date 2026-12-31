package de.felixlf.gradingscale2.entities.sync.notice

import arrow.core.Option
import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * What sync changed by itself, until the teacher has seen it. It never leaves this device. `None` of a write: nothing was
 * written.
 */
interface SyncNotices {
    /**
     * Newest first, and after them what the server did not accept, which ends by itself. Emits the present list at once, and
     * again only if its content differs. All but [SyncNotice.NotAccepted] stay until [markSeen], also after a restart.
     * [SyncNotice.LevelsGone] also leaves when no grade is without its level any more, and [SyncNotice.ScaleGone] when the
     * rubric has another scale, the scale is stored again or no evaluation of the rubric is left. [SyncNotice.RubricIsBack] is
     * listed only while its rubric has an evaluation.
     */
    fun observe(): Flow<ImmutableList<SyncNotice>>

    /**
     * "OK" and "OK to all". By id, so that what changed since the screen was drawn stays; an unknown id does nothing. No grade
     * is deleted: [SyncNotice.GradesSetAside] stays in the list as seen. [SyncNotice.NotAccepted] has no id and cannot be
     * hidden, because its change is still only on this device.
     */
    suspend fun markSeen(ids: Set<Long>): Option<Unit>

    /**
     * "Delete these grades" of the [SyncNotice.GradesSetAside] with [noticeId]: the listed ones, and the notice if none is left.
     * `None` if there is no such notice any more: a grade that changed since the screen was drawn gives it a new id.
     */
    suspend fun deleteSetAsideGrades(noticeId: Long, grades: Set<RowKey>): Option<Unit>

    /** "Try again" for a [SyncNotice.NotAccepted]: the change waits again, which wakes the worker. `None` if it is not refused any more. */
    suspend fun tryAgain(key: RowKey): Option<Unit>
}
