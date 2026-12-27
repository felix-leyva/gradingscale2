package de.felixlf.gradingscale2.export

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.withContext
import java.io.File

/** One "Save as" dialog per file; the second starts in the folder of the first. */
internal class JvmExportFileSaver(
    private val askForFile: SaveFileDialog,
    private val fileManager: FileManager,
    private val dispatcherProvider: DispatcherProvider,
) : ExportFileSaver {
    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
        var folder: File? = null
        return saveOneByOne(
            files = files,
            placeOf = { if (fileManager.canShowFolders) SavedPlace.Folder(it.path) else SavedPlace.Chosen },
            pick = { file ->
                val target = askForFile(file.name, folder)?.absoluteFile?.normalize()
                folder = target?.parentFile
                target?.right() ?: ExportSaveStop.Cancelled.left()
            },
            write = { target, file ->
                withContext(dispatcherProvider.io) { writeReplacing(target, file.content.encodeToByteArray()) }
                    .mapLeft { SaveFailure(it) }
                    .map { SavedExportFile(name = target.name, mimeType = file.mimeType) }
            },
        )
    }

    override suspend fun showInFolder(folder: SavedPlace.Folder) = fileManager.showFolderOf(File(folder.firstFile))
}
