package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableHeaders

/**
 * UI Events/Commands for the Export Exam Table dialog.
 */
internal sealed interface ExportExamTableUIEvent {
    data class SetGradeScale(val gradeScale: GradeScale) : ExportExamTableUIEvent
    data class SetTotalPoints(val points: Double) : ExportExamTableUIEvent
    data class SetHeaders(val headers: TableHeaders) : ExportExamTableUIEvent
    data object ToggleIncludePercentage : ExportExamTableUIEvent
    data object ToggleShowAsRange : ExportExamTableUIEvent
    data object ToggleSortDescending : ExportExamTableUIEvent

    /** Copied ranges are texts too, so they need the separator the saved file already gets. */
    data class CopyWordTable(val decimalSeparator: Char) : ExportExamTableUIEvent
    data class CopyTsvTable(val decimalSeparator: Char) : ExportExamTableUIEvent

    /** [fileName] without extension; [decimalSeparator] for the ranges, which are texts in the file. */
    data class SaveFile(val fileName: String, val decimalSeparator: Char) : ExportExamTableUIEvent
    data object DismissHandled : ExportExamTableUIEvent
}
