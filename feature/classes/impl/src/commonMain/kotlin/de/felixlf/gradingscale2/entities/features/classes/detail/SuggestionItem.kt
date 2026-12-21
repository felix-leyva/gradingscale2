package de.felixlf.gradingscale2.entities.features.classes.detail

/** A stored non-member whose name contains the quick-add query. */
internal data class SuggestionItem(
    val studentId: String,
    val name: String,
    val initials: String,
    /** Other active classes joined " · "; null = "In no class". The UI appends " · already a student". */
    val classesText: String?,
)
