package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.collections.immutable.ImmutableList

/**
 * Grades whose criterion went away through sync, so the teacher did not decide it. Local only: never sent, never put back
 * by themselves (ux v2 15), and in no result.
 */
interface SetAsideGrades {
    /**
     * One per cell: a newer one replaces it. What the server has for the same cell can be in [ParkedRows] beside it. Throws
     * for a cell whose key the server format cannot express, so that the caller's savepoint keeps the grade where it is.
     * Afterwards its rubric needs a [NewNotice.GradesSetAside], or no screen lists the grade.
     */
    suspend fun put(grade: SetAsideGrade)

    /** In a fixed order. One whose stored text is damaged is left out. */
    suspend fun all(): ImmutableList<SetAsideGrade>

    /** Of pupils or evaluations that are not stored any more: no name may outlive its pupil. Else it writes nothing. */
    suspend fun removeWithoutOwner()
}
