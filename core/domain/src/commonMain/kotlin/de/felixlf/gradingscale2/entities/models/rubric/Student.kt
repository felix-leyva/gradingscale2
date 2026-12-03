package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * A student within an evaluation.
 */
@Serializable
data class Student(
    val id: String,
    val name: String,
)
