package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/** One roster line. [leftClass] = removed from the class but kept because they have grades here (§5.5). */
@Serializable
data class RosterStudent(
    val student: Student,
    val leftClass: Boolean = false,
)
