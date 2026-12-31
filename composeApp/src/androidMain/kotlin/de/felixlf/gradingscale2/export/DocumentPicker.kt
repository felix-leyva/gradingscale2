package de.felixlf.gradingscale2.export

import android.net.Uri
import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_answer_lost
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.uicomponents.uitext.uiTextOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connects the saver with the Activity which is there ([ExportSaverHost]). Main thread only.
 *
 * An answer can come when nobody waits any more: the system ended the process or the Activity behind the dialog, or the
 * window was closed. The file is gone with it, as pupil data is not kept for this, so the teacher is told that nothing
 * was saved. The dialog may have made an empty document by then, which goes; one that may have content stays.
 */
internal class DocumentPicker(
    private val documents: Documents,
    private val dispatcherProvider: DispatcherProvider,
    private val showSnackbar: ShowTextSnackbarUseCase,
) {
    private val openRequests = Channel<PickRequest>(Channel.UNLIMITED)
    private val cleanUp = CoroutineScope(dispatcherProvider.io + SupervisorJob())
    private val pending = PendingPick(onLost = ::onLost)

    val requests: Flow<PickRequest> = openRequests.receiveAsFlow()

    suspend fun pick(file: ExportFile): Either<ExportSaveStop, Uri> = withContext(dispatcherProvider.immediate) {
        pending.await { isWaiting -> openRequests.trySend(PickRequest(file.name, file.mimeType, isWaiting)) }
    }

    /** [uri] null = cancelled. */
    fun onAnswer(uri: Uri?) = pending.answer(uri)

    /** The device has no app for such a dialog. */
    fun onNoDialog() = pending.fail()

    private fun onLost(uri: Uri) {
        cleanUp.launch { documents.deleteIfEmpty(uri) }
        showSnackbar.showLong(uiTextOf(Res.string.export_answer_lost))
    }
}
