package de.felixlf.gradingscale2.entities.features.classes.common

/** One row of "Copy the students of" (phone list / desktop dropdown). */
internal data class CopySourceOption(
    val classId: String,
    val name: String,
    val studentCount: Int,
    val isArchived: Boolean,
) {
    val isNameMissing: Boolean = name.isBlank()
}
