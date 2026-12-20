package de.felixlf.gradingscale2.entities.features.rubric.grading

import kotlinx.collections.immutable.ImmutableList

/** Previous / next student in evaluation order, wrapping around like the board (OQ-8). */
internal object StudentCycle {
    /** [step] −1 or +1. An id no longer listed (removed elsewhere) restarts at the edge: next = first, previous = last. */
    fun neighbour(studentIds: ImmutableList<String>, currentId: String, step: Int): String? {
        if (studentIds.isEmpty()) return null
        val index = studentIds.indexOf(currentId)
        return when {
            index >= 0 -> studentIds[(index + step).mod(studentIds.size)]
            step > 0 -> studentIds.first()
            else -> studentIds.last()
        }
    }
}
