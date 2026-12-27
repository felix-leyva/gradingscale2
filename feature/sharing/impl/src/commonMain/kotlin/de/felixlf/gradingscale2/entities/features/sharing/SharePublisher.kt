package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_snackbar_failed
import de.felixlf.gradingscale2.core.ui.resources.share_snackbar_online
import de.felixlf.gradingscale2.core.ui.resources.share_snackbar_review
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * Publishes on an app-lived scope: a call cancelled halfway could leave an item online which nobody was told about.
 * It also outlives the window, so that trying again after a lost answer cannot make a second copy. All calls come from
 * the main thread.
 */
internal class SharePublisher(
    private val catalog: SharedCatalog,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val scope: CoroutineScope,
) {
    private val inFlight = mutableMapOf<NewShare, Deferred<Either<SharingError, PublishedShare>>>()
    private val unanswered = mutableMapOf<ShareTarget, NewShare>()

    fun publish(target: ShareTarget, candidate: NewShare): SharePublication {
        val share = unanswered[target]?.takeIf { it == candidate.copy(id = it.id) } ?: candidate
        unanswered[target] = share
        val result = inFlight[share] ?: start(target, share)
        return SharePublication(share, result)
    }

    /** For a window which is gone: the outcome must not be silent. */
    fun reportBySnackbar(publication: SharePublication) {
        scope.launch {
            val message = publication.result.await().fold(
                ifLeft = { Res.string.share_snackbar_failed },
                ifRight = { if (it.waitsForReview) Res.string.share_snackbar_review else Res.string.share_snackbar_online },
            )
            showSnackbar(ComposeUiText(message, persistentListOf(publication.share.meta.name.trim())), null)
        }
    }

    private fun start(target: ShareTarget, share: NewShare): Deferred<Either<SharingError, PublishedShare>> {
        val result = scope.async { catalog.publish(share).onRight { unanswered.remove(target) } }
        inFlight[share] = result
        // Also runs at once if the call has already ended.
        result.invokeOnCompletion { inFlight.remove(share) }
        return result
    }
}
