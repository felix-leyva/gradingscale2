package de.felixlf.gradingscale2.entities.features.rubric.grading

/** One clickable descriptor of the desktop grid: leaf × level. */
internal data class GradingGridCell(
    val criterionId: String,
    val levelKey: String,
    /** Descriptor, or the level name when blank (italic; "from the grade scale" only when [isGradeLevel], #22 OQ-3). */
    val text: String,
    val isFallback: Boolean,
    val isGradeLevel: Boolean,
    val isSelected: Boolean,
    /** OQ-3: "entered 88%" on the selected cell of an exact value, so the teacher sees why the subtotal differs. */
    val enteredPercentText: String?,
) {
    val key: String = "$criterionId/$levelKey"

    /** Ticket: clicking the selected cell does nothing — no write, and an exact value stays. */
    val chooseCommand: GradeStudentCommand.ChooseLevel? =
        if (isSelected) null else GradeStudentCommand.ChooseLevel(criterionId, levelKey)
}
