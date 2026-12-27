package de.felixlf.gradingscale2.export

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext

/** The "Save as" dialog of the system. */
internal class JvmExportFileSaver(
    private val askForFile: SaveFileDialog,
    private val dispatcherProvider: DispatcherProvider,
) : ExportFileSaver {
    override suspend fun save(file: ExportFile): ExportSaveResult = pickThenWrite(
        pick = { askForFile(file.name)?.right() ?: ExportSaveStop.Cancelled.left() },
        write = { target ->
            withContext(dispatcherProvider.io) { writeReplacing(target, file.content.encodeToByteArray()) }.mapLeft { SaveFailure(it) }
        },
    )
}
