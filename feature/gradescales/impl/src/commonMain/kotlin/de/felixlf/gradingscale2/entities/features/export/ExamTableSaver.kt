package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_download_started
import de.felixlf.gradingscale2.core.ui.resources.export_saved
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase

/** Saves the grade table as a file and tells about it. */
internal class ExamTableSaver(
    private val formatter: SheetTableFormatter,
    private val saver: ExportFileSaver,
    private val showSnackbar: ShowSnackbarUseCase,
) {
    suspend fun save(table: SheetTable, fileName: String, decimalSeparator: Char): ExportSaveResult {
        val content = formatter.csv(table, CsvDialect.forDecimalSeparator(decimalSeparator))
        return saver.save(ExportFile(name = fileName, mimeType = "text/csv", content = content))
    }

    /** Waits until the message is gone. After a share sheet nothing is said: the app which took the file has shown what it did. */
    suspend fun tellAbout(place: SavedPlace) {
        val message = when (place) {
            SavedPlace.Chosen -> Res.string.export_saved
            SavedPlace.Downloads -> Res.string.export_download_started
            SavedPlace.Shared -> return
        }
        showSnackbar(message = message, actionLabel = null, duration = null)
    }
}
