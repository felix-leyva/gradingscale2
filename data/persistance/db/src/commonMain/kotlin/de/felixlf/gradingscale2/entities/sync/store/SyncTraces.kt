package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/**
 * What sync still says about something that the teacher deletes here. The DAOs call it in the transaction of the deletion and
 * after it: a pull would tidy up too, but without an account there is none. Without sync it only reads two empty tables.
 */
internal class SyncTraces(
    private val setAsideGrades: SetAsideGrades,
    private val queries: SyncNoticeQueries,
) {
    /** Grades that were set aside for a pupil or an evaluation that has gone. */
    suspend fun removeWithoutOwner() = setAsideGrades.removeWithoutOwner()

    /** The same, and the notices that are about the pupil. */
    suspend fun removeOfStudent(studentId: String) {
        removeWithoutOwner()
        queries.selectNoticeSubjects().awaitAsList()
            .filter { notice -> RowKeyCodec.decode(notice.subject).getOrNull()?.studentId() == studentId }
            .forEach { queries.removeNotice(it.id) }
    }

    private fun RowKey.studentId(): String? = when (collection) {
        SyncCollectionType.Students -> components[0]
        SyncCollectionType.ClassMembers,
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> components[1]
        SyncCollectionType.GradeScales,
        SyncCollectionType.Grades,
        SyncCollectionType.Rubrics,
        SyncCollectionType.Classes,
        SyncCollectionType.Evaluations,
        -> null
    }
}
