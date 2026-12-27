package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred

/** Saves everything, or stops after [savesBeforeStop] files with [stop]. */
internal class FakeExportFileSaver : ExportFileSaver {
    /** The names asked for, one list per call. */
    val calls = mutableListOf<List<String>>()
    val shownFolders = mutableListOf<SavedPlace.Folder>()
    var stop: ExportSaveStop? = null
    var savesBeforeStop = 0
    var isOlderFileIncomplete = false
    var place: SavedPlace = SavedPlace.Chosen

    /** What the teacher types into the dialog instead of the suggested name. */
    var rename: (String) -> String = { it }

    /** Holds the dialog open until it completes. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
        calls += files.map { it.name }
        gate?.await()
        val saved = if (stop == null) files else files.take(savesBeforeStop)
        return ExportSaveResult(
            saved = saved.map { SavedExportFile(rename(it.name), it.mimeType) }.toImmutableList(),
            place = if (saved.isEmpty()) SavedPlace.Chosen else place,
            stop = stop,
            isOlderFileIncomplete = isOlderFileIncomplete,
        )
    }

    override suspend fun showInFolder(folder: SavedPlace.Folder) {
        shownFolders += folder
    }
}
