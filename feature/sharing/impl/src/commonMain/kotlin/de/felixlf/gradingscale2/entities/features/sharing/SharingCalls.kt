package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_already
import de.felixlf.gradingscale2.core.ui.resources.report_sent
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stop sharing and report run on an app-lived scope: a window closed halfway must not leave a teacher thinking that
 * something was done which was dropped. It also remembers what was stopped, so that no window keeps or gets back its
 * line. All calls come from the main thread.
 */
internal class SharingCalls(
    private val catalog: SharedCatalog,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val scope: CoroutineScope,
) {
    private val stops = mutableMapOf<ShareId, Deferred<Either<SharingError, Unit>>>()
    private val stoppedByNow = MutableStateFlow(persistentSetOf<StoppedShare>())

    val stopped: StateFlow<PersistentSet<StoppedShare>> = stoppedByNow.asStateFlow()

    suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> = catalog.mine()

    /** A second call for an item which is being stopped joins the first. */
    fun stop(share: OwnShare): Deferred<Either<SharingError, Unit>> {
        stops[share.id]?.let { return it }
        val call = scope.async {
            catalog.remove(share.id).onRight { stoppedByNow.update { it.adding(StoppedShare(share)) } }
        }
        stops[share.id] = call
        // Also runs at once if the call has already ended.
        call.invokeOnCompletion { stops.remove(share.id) }
        return call
    }

    /** A sent report is always confirmed: the window closes with it. */
    fun report(subject: ReportSubject, reason: ReportReason): Deferred<Either<SharingError, ReportReceipt>> = scope.async {
        val receipt = when (subject) {
            is ReportSubject.Item -> catalog.report(subject.id, reason)
            is ReportSubject.Person -> catalog.reportPerson(subject.id, subject.by, reason)
        }
        receipt.onRight { announce(ComposeUiText(messageOf(it), persistentListOf())) }
    }

    /** For a window which is gone: what [messageOf] makes of the outcome of [call] is shown, if anything. */
    fun <T> announceLater(call: Deferred<T>, messageOf: (T) -> UiText?) {
        scope.launch { messageOf(call.await())?.let(::announce) }
    }

    /** Not awaited: showing a snackbar can last as long as it is on screen. */
    private fun announce(message: UiText) {
        scope.launch { showSnackbar(message, null) }
    }

    private fun messageOf(receipt: ReportReceipt) = when (receipt) {
        ReportReceipt.Sent -> Res.string.report_sent
        ReportReceipt.AlreadyReported -> Res.string.report_already
    }
}
