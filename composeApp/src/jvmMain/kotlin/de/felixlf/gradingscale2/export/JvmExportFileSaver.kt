package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.getOrElse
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
import java.nio.file.Files

/** One "Save as" dialog per file; the second starts in the folder of the first. */
internal class JvmExportFileSaver(
    private val askForFile: SaveFileDialog,
    private val fileManager: FileManager,
    private val dispatcherProvider: DispatcherProvider,
) : ExportFileSaver {
    /** The files written by the last calls, by MIME type: "Try again" must not replace them. */
    private var written = emptyMap<String, File>()

    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
        // "Try again" asks only for what is missing, so a written file of another type is one to keep.
        val kept = written.filterKeys { mimeType -> files.none { it.mimeType == mimeType } }
        val added = mutableMapOf<String, File>()
        var folder: File? = null
        val result = saveOneByOne(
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
                    .onRight { added[file.mimeType] = target }
            },
            taken = kept.values,
            isSamePlace = ::isSameFile,
        )
        written = kept + added
        return result
    }

    /** Asks the file system, as two names can be one file: a link, or a volume which ignores case. */
    private suspend fun isSameFile(earlier: File, target: File): Boolean = withContext(dispatcherProvider.io) {
        earlier.exists() && Either.catch { Files.isSameFile(earlier.toPath(), target.toPath()) }.getOrElse { false }
    }

    override suspend fun showInFolder(folder: SavedPlace.Folder) = fileManager.showFolderOf(File(folder.firstFile))
}
