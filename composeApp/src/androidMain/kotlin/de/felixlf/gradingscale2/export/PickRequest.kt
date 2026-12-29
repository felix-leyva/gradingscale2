package de.felixlf.gradingscale2.export

import android.net.Uri
import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import kotlinx.coroutines.CancellableContinuation

/** One "Save as" dialog, and who waits for its answer. */
internal class PickRequest(
    val name: String,
    val mimeType: String,
    val continuation: CancellableContinuation<Either<ExportSaveStop, Uri>>,
) {
    /** False once the export window was closed: no dialog may open then. */
    val isWaiting: Boolean get() = continuation.isActive
}
