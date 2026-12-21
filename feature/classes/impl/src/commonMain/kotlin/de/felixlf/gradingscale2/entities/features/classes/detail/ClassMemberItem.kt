package de.felixlf.gradingscale2.entities.features.classes.detail

internal data class ClassMemberItem(
    val studentId: String,
    val name: String,
    /** Two letters (first + last word); "?" for a blank name. Computed once (StudentInitials). */
    val initials: String,
    /** Other active classes joined ", "; null → no line (phone) / "–" (desktop). */
    val alsoInText: String?,
) {
    val isNameMissing: Boolean = name.isBlank()
}
