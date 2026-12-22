package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * One roster line. [leftClass] = removed from the class while they had grades here (§5.5). The line stays, even after the
 * last of those grades is cleared.
 */
@Serializable
data class RosterStudent(
    val student: Student,
    val leftClass: Boolean = false,
)
