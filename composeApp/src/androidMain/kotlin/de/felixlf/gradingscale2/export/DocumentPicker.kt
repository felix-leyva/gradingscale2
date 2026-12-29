package de.felixlf.gradingscale2.export

import android.net.Uri
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Connects the saver with the Activity which is there ([ExportSaverHost]). Main thread only.
 *
 * An answer can come when nobody waits any more: the system ended the process or the Activity behind the dialog, or the
 * window was closed. The dialog may have made an empty document by then, which goes; one that may have content stays.
 */
internal class DocumentPicker(
    private val documents: Documents,
    private val dispatcherProvider: DispatcherProvider,
) {
    private val openRequests = Channel<PickRequest>(Channel.UNLIMITED)
    private val cleanUp = CoroutineScope(dispatcherProvider.io + SupervisorJob())
    private var waiting: PickRequest? = null

    val requests: Flow<PickRequest> = openRequests.receiveAsFlow()

    suspend fun pick(file: ExportFile): Either<ExportSaveStop, Uri> = withContext(dispatcherProvider.immediate) {
        suspendCancellableCoroutine { continuation ->
            val request = PickRequest(file.name, file.mimeType, continuation)
            waiting = request
            openRequests.trySend(request)
        }
    }

    /** [uri] null = cancelled. */
    fun onAnswer(uri: Uri?) {
        val request = takeWaiting()
        when {
            request == null -> uri?.let(::deleteIfEmpty)
            uri == null -> request.answer(ExportSaveStop.Cancelled.left())
            else -> request.answer(uri.right())
        }
    }

    /** The device has no app for such a dialog. */
    fun onNoDialog() {
        takeWaiting()?.answer(ExportSaveStop.Failed.left())
    }

    private fun takeWaiting(): PickRequest? = waiting?.takeIf { it.isWaiting }.also { waiting = null }

    /** The waiting window can still close between this answer and its turn to run. */
    private fun PickRequest.answer(answer: Either<ExportSaveStop, Uri>) =
        continuation.resume(answer) { _, unused, _ -> unused.onRight(::deleteIfEmpty) }

    private fun deleteIfEmpty(uri: Uri) {
        cleanUp.launch { documents.deleteIfEmpty(uri) }
    }
}
