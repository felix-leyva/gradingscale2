package de.felixlf.gradingscale2.entities.models.rubric

/** A class as shown next to a student ("Also in …", "9a · Spanish club"); archived kept so callers can hide it (§5.2). */
data class ClassRef(
    val id: String,
    val name: String,
    val archived: Boolean,
)
