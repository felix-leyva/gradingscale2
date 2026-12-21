package de.felixlf.gradingscale2.entities.features.classes.list

/** One class card (phone) / navigation item (desktop). */
internal data class ClassCardItem(
    val classId: String,
    val name: String,
    val studentCount: Int,
    val evaluationCount: Int,
    /** Member names A–Z joined ", " once here, not per recomposition; "" → "No students yet". */
    val namesPreview: String,
    val isArchived: Boolean,
) {
    val isNameMissing: Boolean = name.isBlank()
}
