package de.felixlf.gradingscale2.entities.features.dataexport

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.GradesCsvExport
import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts
import de.felixlf.gradingscale2.entities.usecases.ExportDataAsJsonUseCase
import de.felixlf.gradingscale2.entities.usecases.ExportGradesAsCsvUseCase
import de.felixlf.gradingscale2.entities.usecases.GetExportSummaryUseCase
import kotlinx.coroutines.CoroutineScope

/** The stored data and the dialogs of one window. */
internal class ExportTestRun {
    val saver = FakeExportFileSaver()
    var summary: Either<DataExportError, ExportSummary> = ExportSummary(3, 2, 25, 6).right()
    var canReadEverything = true
    var canReadGrades = true

    /** What was read, in order. */
    val reads = mutableListOf<String>()
    val dialects = mutableListOf<CsvDialect>()
    val texts = mutableListOf<GradesCsvTexts>()

    fun uiModel(scope: CoroutineScope) = ExportUIModelImpl(
        scope = scope,
        getSummary = GetExportSummaryUseCase {
            reads += "summary"
            summary
        },
        attempt = ExportAttempt(
            ExportFilesBuilder(
                exportDataAsJson = ExportDataAsJsonUseCase {
                    reads += "json"
                    if (canReadEverything) ExportFile(JSON, "application/json", "{}").right() else DataExportError.ReadFailed.left()
                },
                exportGradesAsCsv = ExportGradesAsCsvUseCase { texts, dialect ->
                    reads += "csv"
                    this.texts += texts
                    dialects += dialect
                    if (canReadGrades) csv.right() else DataExportError.ReadFailed.left()
                },
            ),
            saver,
        ),
        saver = saver,
    )

    private val csv = GradesCsvExport(ExportFile(CSV, "text/csv", "Ana;1"), rowCount = 1, notCalculatedCount = 0, unreadableCount = 0)

    companion object {
        const val JSON = "everything.json"
        const val CSV = "grades.csv"
        val csvTexts = GradesCsvTexts(
            "Class", "Evaluation", "Rubric", "Subject", "Student", "Left", "Status", "Graded", "All", "Percent", "Grade",
            "Yes", "Not started", "In progress", "Complete", "Not readable", "Not calculated",
        )
        val export = ExportCommand.Export(csvTexts, decimalSeparator = ',')
    }
}
