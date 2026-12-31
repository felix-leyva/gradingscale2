package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_download_started
import de.felixlf.gradingscale2.core.ui.resources.export_saved
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase

/** Saves the grade table as a file and tells about it. */
internal class ExamTableSaver(
    private val workbooks: WorkbookWriter,
    private val saver: ExportFileSaver,
    private val showSnackbar: ShowSnackbarUseCase,
) {
    /** [name] without extension. */
    suspend fun save(table: SheetTable, name: String): ExportSaveResult = saver.save(workbooks.write(table, name))

    /** Waits until the message is gone. After a share sheet nothing is said: the app which took the file has shown what it did. */
    suspend fun tellAbout(place: SavedPlace) {
        when (place) {
            SavedPlace.Chosen -> showSnackbar(Res.string.export_saved, actionLabel = null, duration = null)
            SavedPlace.Downloads ->
                showSnackbar(Res.string.export_download_started, actionLabel = null, duration = ShowSnackbarUseCase.SnackbarDuration.Long)
            SavedPlace.Shared -> Unit
        }
    }
}
