package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext

/** The "Save as" dialog of the system, which needs no permission. */
internal class AndroidExportFileSaver(
    private val picker: DocumentPicker,
    private val documents: Documents,
    private val dispatcherProvider: DispatcherProvider,
) : ExportFileSaver {
    override suspend fun save(file: ExportFile): ExportSaveResult = pickThenWrite(
        pick = { picker.pick(file) },
        write = { uri -> withContext(dispatcherProvider.io) { documents.write(uri, file) } },
    )
}
