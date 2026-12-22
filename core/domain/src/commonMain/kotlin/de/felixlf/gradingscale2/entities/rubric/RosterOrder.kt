package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

/**
 * One order for every roster list (details, student pickers, Previous / Next, position, first student, counts): the
 * class's members A–Z by [NameOrder], as in the class (§5.1), then students who left it A–Z, so "No longer in 9b" is one
 * block at the end (§5.5). Exact namesakes keep the order of the roster, which is read oldest student first, so they are
 * in the same order as on the class screen.
 */
object RosterOrder {
    private val membersFirstByName: Comparator<RosterStudent> =
        compareBy<RosterStudent> { it.leftClass }.thenBy(NameOrder) { it.student.name }

    /**
     * [gradedStudentIds] null = grades unknown (rubric or scale missing): every row is kept. Otherwise a leaver without
     * any grade is left out: removed from the class with nothing to keep, so gone from the evaluation (§5.5). Only
     * hidden, never deleted: back in the class they are listed again. [keepStudentId] is the student open in grading,
     * so clearing their last grade never pulls them away.
     */
    fun of(
        roster: ImmutableList<RosterStudent>,
        gradedStudentIds: ImmutableSet<String>?,
        keepStudentId: String? = null,
    ): ImmutableList<RosterStudent> = roster
        .filter { !it.leftClass || gradedStudentIds == null || it.student.id in gradedStudentIds || it.student.id == keepStudentId }
        .sortedWith(membersFirstByName)
        .toImmutableList()
}
