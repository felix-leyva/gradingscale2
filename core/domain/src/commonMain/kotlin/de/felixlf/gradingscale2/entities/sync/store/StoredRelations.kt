package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList

/** Questions over several tables that no single row answers. Read only: every decision is made in `:core:sync`. */
interface StoredRelations {
    /** "One per grade" rubrics on this scale without a copy of its levels, damaged ones too, in the order of their ids. */
    suspend fun rubricsWithoutLevelsOf(scaleId: String): ImmutableList<RowKey>

    /** All rubrics on this scale, in both level modes, in the order of their ids. */
    suspend fun rubricsOf(scaleId: String): ImmutableList<RowKey>

    /** All "one per grade" rubrics on this scale, with or without a copy of its levels, in the order of their ids. */
    suspend fun onePerGradeRubricsOf(scaleId: String): ImmutableList<RowKey>

    /**
     * Student ids that an evaluation of the class has on its roster as not left, although they are no members of the class.
     * Each once, in the order of lists: `sort_key`, then id.
     */
    suspend fun studentsMissingInClass(classId: String): ImmutableList<String>

    /** The position after the last member of the class; 0 if it has none. */
    suspend fun nextMemberPosition(classId: String): Int

    /** The stored memberships of the class, damaged or not, in the order of its list. */
    suspend fun membersOf(classId: String): ImmutableList<RowKey>

    /** The evaluations of the class, in the order of lists: `sort_key`, then id. */
    suspend fun evaluationsOf(classId: String): ImmutableList<RowKey>

    /** The first evaluation with the rubric, in the same order: the one that a [NewNotice.RubricIsBack] names. */
    suspend fun firstEvaluationWith(rubricId: String): RowKey?

    /** The rubric that has the criterion, also if no evaluation uses it any more. Null if the criterion is not stored. */
    suspend fun rubricWith(criterionId: String): RowKey?

    /** The position after the last row on the roster of the evaluation; 0 if it has none. */
    suspend fun nextRosterPosition(evaluationId: String): Int

    /**
     * Where a roster does not follow its class: members who are not on it or marked as left, and pupils on it who are neither
     * members nor marked as left. Within an evaluation in the order of lists: `sort_key` of the pupil, then id.
     */
    suspend fun rosterDifferences(): ImmutableList<RosterDifference>

    /**
     * Children (levels of scales, members, evaluations, roster rows, grades) that `sync_row` has as alive, that are not stored
     * and have no unsent entry: they went with a parent, and nobody has told the server. A member, a roster row or a grade is
     * among them only if its class, evaluation or pupil is not stored either. The keys of the others do not name their parent.
     */
    suspend fun childrenOnlyOnServer(): ImmutableList<RowKey>

    /**
     * Scales, rubrics, classes and pupils that `sync_row` has as alive, that are not stored and have no unsent entry. Nothing
     * takes them along, so there are none unless the sync tables and the stored rows do not belong together.
     */
    suspend fun rootsOnlyOnServer(): ImmutableList<RowKey>
}
