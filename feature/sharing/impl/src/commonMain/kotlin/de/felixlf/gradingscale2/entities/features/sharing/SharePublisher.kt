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
import org.jetbrains.compose.resources.StringResource

/**
 * Publishes on an app-lived scope: a call cancelled halfway could leave an item online which nobody was told about, and
 * a window closed while the item is still being read must not drop the share silently. It also outlives the window, so
 * that trying again after a lost answer cannot make a second copy. All calls come from the main thread.
 */
internal class SharePublisher(
    private val catalog: SharedCatalog,
    private val showSnackbar: ShowTextSnackbarUseCase,
    private val scope: CoroutineScope,
) {
    private val inFlight = mutableMapOf<NewShare, Deferred<Either<SharingError, PublishedShare>>>()
    private val unanswered = mutableMapOf<ShareTarget, NewShare>()

    /** [draft] makes what to send; it runs on this scope too. */
    fun publish(target: ShareTarget, name: String, draft: suspend () -> Either<ShareBlocker, NewShare>): SharePublication {
        val outcome = scope.async {
            draft().fold(ifLeft = ShareOutcome::Blocked, ifRight = { send(target, it) })
        }
        return SharePublication(name, outcome)
    }

    /** For a window which is gone: the outcome must not be silent. */
    fun reportBySnackbar(publication: SharePublication) {
        scope.launch {
            val message = messageOf(publication.outcome.await())
            showSnackbar(ComposeUiText(message, persistentListOf(publication.name)), null)
        }
    }

    private fun messageOf(outcome: ShareOutcome): StringResource = when (outcome) {
        is ShareOutcome.Blocked -> Res.string.share_snackbar_failed
        is ShareOutcome.Sent -> outcome.result.fold(
            ifLeft = { Res.string.share_snackbar_failed },
            ifRight = { if (it.waitsForReview) Res.string.share_snackbar_review else Res.string.share_snackbar_online },
        )
    }

    private suspend fun send(target: ShareTarget, candidate: NewShare): ShareOutcome {
        val share = unanswered[target]?.takeIf { it == candidate.copy(id = it.id) } ?: candidate
        unanswered[target] = share
        val result = inFlight[share] ?: start(target, share)
        return ShareOutcome.Sent(share, result.await())
    }

    private fun start(target: ShareTarget, share: NewShare): Deferred<Either<SharingError, PublishedShare>> {
        val result = scope.async {
            catalog.publish(share)
                .onRight { forget(target, share) }
                // Refused for good, for example because an earlier try landed under another sign-in: a kept id would fail
                // for ever.
                .onLeft { if (it == SharingError.Rejected) forget(target, share) }
        }
        inFlight[share] = result
        // Also runs at once if the call has already ended.
        result.invokeOnCompletion { inFlight.remove(share) }
        return result
    }

    /** Only the try which ended: a later one for the same item may still need its id. */
    private fun forget(target: ShareTarget, share: NewShare) {
        if (unanswered[target] == share) unanswered.remove(target)
    }
}
