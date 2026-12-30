package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.QuickPercent

internal sealed interface GradeStudentCommand {
    /** Route arguments as a command (editor pattern); a repeated Load with the same ids is a no-op. */
    data class Load(val evaluationId: String, val studentId: String) : GradeStudentCommand

    /** From the student sheet; closes it. */
    data class SelectStudent(val studentId: String) : GradeStudentCommand

    /** ‹ in the header; wraps from the first to the last student. */
    data object PreviousStudent : GradeStudentCommand

    /** › in the header; wraps from the last to the first student. */
    data object NextStudent : GradeStudentCommand

    data class OpenLevelSheet(val criterionId: String) : GradeStudentCommand

    data object OpenStudentSheet : GradeStudentCommand

    data object OpenCalculationSheet : GradeStudentCommand

    data object CloseSheet : GradeStudentCommand

    /** Carries the criterion so #23's grid (no sheet) sends the same command; auto-advance only acts on the open sheet. */
    data class ChooseLevel(val criterionId: String, val levelKey: String) : GradeStudentCommand

    data class SetExactPercentText(val text: String) : GradeStudentCommand

    /** "Set" (or the keyboard's Done) on the open level sheet. */
    data object ApplyExactPercent : GradeStudentCommand

    /** Names the value and is no toggle, so a double click before the result arrives cannot flip it back (see quickPercentCommand). */
    data class SetQuickPercent(val criterionId: String, val percent: QuickPercent) : GradeStudentCommand

    data class ClearGrade(val criterionId: String) : GradeStudentCommand

    data class SetAutoAdvance(val enabled: Boolean) : GradeStudentCommand

    /** "Swap axes" on desktop: an idempotent value (not a toggle) so a double click or a resent command cannot flip it back. */
    data class SetAxesSwapped(val swapped: Boolean) : GradeStudentCommand
}
