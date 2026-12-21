package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.ImmutableList

/**
 * Everything StudentDao.deleteStudent removed, read in the same transaction, so Undo restores exactly this.
 * [classIds] are the memberships (their order is not kept: members are shown A–Z); [rosterEntries] follow the
 * evaluations' storage order at delete time.
 */
data class DeletedStudent(
    val student: Student,
    val classIds: ImmutableList<String>,
    val rosterEntries: ImmutableList<DeletedRosterEntry>,
    val grades: ImmutableList<CriterionGrade>,
) {
    /** Same rule as the delete confirmation and StudentDetails: evaluations with at least one stored grade. */
    val gradedEvaluationCount: Int = grades.map { it.evaluationId }.distinct().size
}
