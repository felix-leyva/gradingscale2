package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.SavedPlace

/** A share sheet. iOS does not tell where the file went, so the result claims no more than handing it over. */
internal class IosExportFileSaver(
    private val folder: ExportFolder,
    private val shareSheet: ShareSheet,
) : ExportFileSaver {
    override suspend fun save(file: ExportFile): ExportSaveResult {
        val stop = folder.write(file).fold(ifLeft = { it }, ifRight = { url -> shareSheet.share(url) })
        folder.deleteUnlessTaken(stop)
        return stop?.let { ExportSaveResult.Stopped(it) } ?: ExportSaveResult.Saved(SavedPlace.Shared)
    }
}
