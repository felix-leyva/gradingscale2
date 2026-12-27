package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** All files in one share sheet. iOS does not tell where they went, so the result claims no more than handing them over. */
internal class IosExportFileSaver(
    private val folder: ExportFolder,
    private val shareSheet: ShareSheet,
) : ExportFileSaver {
    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
        val result = folder.write(files).fold(ifLeft = ::stopped) { urls -> shareSheet.share(urls)?.let(::stopped) ?: handedOver(files) }
        folder.deleteUnlessTaken(result.stop)
        return result
    }

    private fun stopped(stop: ExportSaveStop) = ExportSaveResult(saved = persistentListOf(), place = SavedPlace.Shared, stop = stop)

    private fun handedOver(files: List<ExportFile>) = ExportSaveResult(
        saved = files.map { SavedExportFile(it.name, it.mimeType) }.toImmutableList(),
        place = SavedPlace.Shared,
        stop = null,
    )
}
