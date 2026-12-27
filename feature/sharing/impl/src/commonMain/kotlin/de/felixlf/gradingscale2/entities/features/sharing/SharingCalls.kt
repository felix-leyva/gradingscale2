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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * Stop sharing and report run on an app-lived scope: a window closed halfway must not leave a teacher thinking that
 * something was done which was dropped. It also remembers what was stopped, so that a list read meanwhile cannot bring
 * a line back. All calls come from the main thread.
 */
internal class SharingCalls(
    private val catalog: SharedCatalog,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val scope: CoroutineScope,
) {
    private val stops = mutableMapOf<ShareId, Deferred<Either<SharingError, Unit>>>()
    private val stopped = mutableSetOf<ShareId>()

    suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> =
        catalog.mine().map { shares -> shares.filterNot { it.id in stopped }.toImmutableList() }

    /** A second call for an item which is being stopped joins the first. */
    fun stop(id: ShareId): Deferred<Either<SharingError, Unit>> {
        stops[id]?.let { return it }
        val call = scope.async { catalog.remove(id).onRight { stopped += id } }
        stops[id] = call
        // Also runs at once if the call has already ended.
        call.invokeOnCompletion { stops.remove(id) }
        return call
    }

    /** A sent report is always confirmed: the window closes with it. */
    fun report(id: ShareId, reason: ReportReason): Deferred<Either<SharingError, ReportReceipt>> = scope.async {
        catalog.report(id, reason).onRight { announce(ComposeUiText(messageOf(it), persistentListOf())) }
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
