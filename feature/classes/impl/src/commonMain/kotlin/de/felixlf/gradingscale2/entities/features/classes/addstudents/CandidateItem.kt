package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** One checkbox row of Other classes; [classes] is worded by the UI (Active " · ", OnlyArchived ", ", None). */
internal data class CandidateItem(
    val studentId: String,
    val name: String,
    val classes: StudentClassesLine,
    val isSelected: Boolean,
) {
    val isNameMissing: Boolean = name.isBlank()
}
