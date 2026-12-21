package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** The badge and note of one pasted line. */
internal sealed interface PasteRowStatus {
    /** [hasSameNameStudent]: the row was marked "Different person?" → note "A new student with the same name" + "Same person". */
    data class New(val hasSameNameStudent: Boolean) : PasteRowStatus

    /** [classes]: the shared "which classes is this student in" line (also used by Other classes rows). */
    data class Existing(val studentId: String, val classes: StudentClassesLine) : PasteRowStatus

    data object Skipped : PasteRowStatus
}
