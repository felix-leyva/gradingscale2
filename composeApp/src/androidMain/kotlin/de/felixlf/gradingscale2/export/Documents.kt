package de.felixlf.gradingscale2.export

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile

/** The documents a teacher picked. All calls block. */
internal class Documents(
    context: Context,
) {
    private val resolver = context.contentResolver

    fun write(uri: Uri, file: ExportFile): Either<SaveFailure, SavedExportFile> = either {
        val wasEmpty = isKnownToBeEmpty(sizeOf(uri))
        catch({
            // Not "w": that need not cut off the rest of a longer file.
            checkNotNull(resolver.openOutputStream(uri, "wt")) { "no stream" }.use { it.write(file.content.encodeToByteArray()) }
        }) { error ->
            if (wasEmpty) delete(uri)
            raise(SaveFailure(saveStopOf(error), isOlderFileIncomplete = !wasEmpty))
        }
        SavedExportFile(name = nameOf(uri) ?: file.name, mimeType = file.mimeType)
    }

    fun deleteIfEmpty(uri: Uri) {
        if (isKnownToBeEmpty(sizeOf(uri))) delete(uri)
    }

    /** A document which cannot be deleted stays empty; there is nothing more to do about it. */
    private fun delete(uri: Uri) {
        Either.catch { DocumentsContract.deleteDocument(resolver, uri) }
    }

    private fun sizeOf(uri: Uri): Long? = firstCell(uri, OpenableColumns.SIZE)?.toLongOrNull()

    private fun nameOf(uri: Uri): String? = firstCell(uri, OpenableColumns.DISPLAY_NAME)

    private fun firstCell(uri: Uri, column: String): String? = Either.catch {
        resolver.query(uri, arrayOf(column), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
}
