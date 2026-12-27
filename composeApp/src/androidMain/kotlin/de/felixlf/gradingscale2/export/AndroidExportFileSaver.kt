package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.withContext

/**
 * One "Save as" dialog of the system per file, which needs no permission. Not one dialog for a folder: since Android 11
 * that cannot choose Downloads.
 */
internal class AndroidExportFileSaver(
    private val picker: DocumentPicker,
    private val documents: Documents,
    private val dispatcherProvider: DispatcherProvider,
) : ExportFileSaver {
    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult = saveOneByOne(
        files = files,
        placeOf = { SavedPlace.Chosen },
        pick = picker::pick,
        write = { uri, file -> withContext(dispatcherProvider.io) { documents.write(uri, file) } },
    )
}
