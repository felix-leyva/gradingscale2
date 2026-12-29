package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatter
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase

/** Gets a table out of the app and tells about a success; the window which asked closes then. */
internal class TableDelivery(
    private val workbooks: WorkbookWriter,
    private val formatter: SheetTableFormatter,
    private val saver: ExportFileSaver,
    private val clipboard: TableClipboardExporter,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val texts: TableExportTexts,
) {
    /** [name] without extension. A workbook has numbers as such, so the device's separator plays no part. */
    suspend fun save(table: SheetTable, name: String): TableExportOutcome =
        when (val result = saver.save(workbooks.write(table, name))) {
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

    suspend fun copy(table: SheetTable, decimalSeparator: Char): TableExportOutcome {
        val isCopied = clipboard.copyTableToClipboard(
            html = formatter.html(table, decimalSeparator),
            plainText = formatter.tsv(table, decimalSeparator),
        )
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
