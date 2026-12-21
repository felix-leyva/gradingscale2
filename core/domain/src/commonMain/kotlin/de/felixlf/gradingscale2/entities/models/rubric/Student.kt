package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/** A person, stored once: every class and evaluation links this record, so a rename shows everywhere (spec §5.1). */
@Serializable
data class Student(
    val id: String,
    val name: String,
)
