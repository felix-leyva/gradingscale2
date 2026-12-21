package de.felixlf.gradingscale2.entities.features.classes.students

internal data class StudentRowItem(
    val studentId: String,
    val name: String,
    val initials: String,
    /** Active classes joined " · " (archived hidden, OQ-12); null → "No class". */
    val classesText: String?,
    val isSelected: Boolean,
) {
    val isNameMissing: Boolean = name.isBlank()
}
