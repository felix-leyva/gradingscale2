package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatter
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase

/** Gets a table out of the app and tells about a success; the window which asked closes then. */
internal class TableDelivery(
    private val formatter: SheetTableFormatter,
    private val saver: ExportFileSaver,
    private val clipboard: TableClipboardExporter,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val texts: TableExportTexts,
) {
    suspend fun save(table: SheetTable, fileName: String, decimalSeparator: Char): TableExportOutcome {
        val content = formatter.csv(table, CsvDialect.forDecimalSeparator(decimalSeparator))
        return when (val result = saver.save(ExportFile(name = fileName, mimeType = "text/csv", content = content))) {
            is ExportSaveResult.Saved -> {
                tellAbout(result.place)
                TableExportOutcome.Delivered
            }
            is ExportSaveResult.Stopped ->
                if (result.stop == ExportSaveStop.Cancelled) {
                    TableExportOutcome.Cancelled
                } else {
                    TableExportOutcome.Failed(TableExportError.NotSaved(result))
                }
        }
    }

    suspend fun copy(table: SheetTable, decimalSeparator: Char): TableExportOutcome {
        val dialect = CsvDialect.forDecimalSeparator(decimalSeparator)
        val isCopied = clipboard.copyTableToClipboard(html = formatter.html(table, dialect), plainText = formatter.tsv(table, dialect))
        if (!isCopied) return TableExportOutcome.Failed(TableExportError.NotCopied)
        showSnackbar(texts.tableCopied, onUndo = null)
        return TableExportOutcome.Delivered
    }

    /** After a share sheet nothing is said: the app which took the file has shown what it did. */
    private fun tellAbout(place: SavedPlace) {
        val message = when (place) {
            SavedPlace.Chosen -> texts.fileSaved
            SavedPlace.Downloads -> texts.downloadStarted
            SavedPlace.Shared -> null
        }
        message?.let { showSnackbar(it, onUndo = null) }
    }
}
