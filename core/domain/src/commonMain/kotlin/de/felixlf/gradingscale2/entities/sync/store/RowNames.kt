package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf

/** What a teacher calls a row, for a notice about it. Null if it is not stored or nobody can read it. */
class RowNames(private val localRows: LocalRows) {
    /** That of the pupil for what belongs to one, and of the scale for its levels. */
    suspend fun nameOf(key: RowKey): String? = when (key.collection) {
        SyncCollectionType.Grades -> (itemOf(key) as? SyncItem.Grade)?.let { nameOf(it.parents.single()) }
        SyncCollectionType.ClassMembers,
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> nameOf(RowKey(SyncCollectionType.Students, persistentListOf(key.components[1])))
        SyncCollectionType.GradeScales,
        SyncCollectionType.Rubrics,
        SyncCollectionType.Classes,
        SyncCollectionType.Students,
        SyncCollectionType.Evaluations,
        -> itemOf(key)?.let(::ownNameOf)
    }

    /** Only for one grade or one pupil in an evaluation. */
    suspend fun evaluationNameOf(key: RowKey): String? = when (key.collection) {
        SyncCollectionType.RosterRows,
        SyncCollectionType.CriterionGrades,
        -> nameOf(RowKey(SyncCollectionType.Evaluations, persistentListOf(key.components[0])))
        else -> null
    }

    /** Null for what has no name of its own. */
    fun ownNameOf(item: SyncItem): String? = when (item) {
        is SyncItem.GradeScale -> item.name
        is SyncItem.Rubric -> item.rubric.name
        is SyncItem.SchoolClass -> item.name
        is SyncItem.Student -> item.name
        is SyncItem.Evaluation -> item.name
        is SyncItem.Grade, is SyncItem.ClassMember, is SyncItem.RosterRow, is SyncItem.CriterionGrade -> null
    }

    private suspend fun itemOf(key: RowKey): SyncItem? = (localRows.read(key) as? LocalRow.Present)?.item
}
