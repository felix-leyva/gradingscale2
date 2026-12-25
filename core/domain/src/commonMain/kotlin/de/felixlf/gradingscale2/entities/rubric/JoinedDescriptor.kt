package de.felixlf.gradingscale2.entities.rubric

/** The [text] of one new cell. [joinedCount]: how many texts were added to the first one; identical ones do not count. */
internal data class JoinedDescriptor(
    val text: String,
    val joinedCount: Int,
)
