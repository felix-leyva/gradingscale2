package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIState
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionMessage
import de.felixlf.gradingscale2.entities.features.account.delete.LocalDataEnd
import de.felixlf.gradingscale2.entities.features.account.delete.OtherSession
import de.felixlf.gradingscale2.entities.features.account.delete.SharesOffer
import de.felixlf.gradingscale2.entities.features.account.delete.SignInProofKind
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountContent
import de.felixlf.gradingscale2.features.account.delete.previewDeletion
import de.felixlf.gradingscale2.features.account.delete.previewShares
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test

/** PNGs of every state of the delete window; renders only when PREVIEW_OUTPUT_DIR is set. */
class DeleteAccountPreviewRenderTest {
    private val google = previewDeletion.copy(proof = SignInProofKind.Google)
    private val neverSynced = google.copy(overview = previewDeletion.overview?.copy(belongsTo = LocalDataOwner.NoAccount))
    private val wrongPassword =
        DeletionMessage.ProofRefused(ConfirmSignInError.Failed(AccountError.WrongCredentials), isNothingChanged = true)
    private val otherGoogle = DeletionMessage.ProofRefused(ConfirmSignInError.OtherAccount, isNothingChanged = true)
    private val expired = DeletionMessage.ProofRefused(ConfirmSignInError.Failed(AccountError.SessionExpired), isNothingChanged = true)

    private fun done(data: LocalDataEnd, isNow: Boolean) = DeleteAccountUIState(DeleteAccountStep.Done(data, isAccountDeletedNow = isNow))

    private val twoShares = previewShares
    private val finish = DeleteAccountStep.Finish(canCancel = false)

    private val states = mapOf(
        "01-google" to google,
        "02-google-never-synced-remove" to neverSynced.copy(removesLocalData = true),
        "03-google-other-account" to google.copy(message = otherGoogle),
        "04-password" to previewDeletion,
        "05-password-wrong" to previewDeletion.copy(message = wrongPassword),
        "06-password-busy" to previewDeletion.copy(isBusy = true),
        "07-expired" to google.copy(message = expired),
        "08-data-of-another-account" to google.copy(overview = google.overview?.copy(belongsTo = LocalDataOwner.OtherAccount)),
        "09-data-unreadable" to google.copy(overview = null),
        "10-finish" to google.copy(step = DeleteAccountStep.Finish(canCancel = false), removesLocalData = true),
        "11-finish-cancel-offline" to google.copy(
            step = DeleteAccountStep.Finish(canCancel = true),
            message = DeletionMessage.Failed(AccountError.Offline),
        ),
        "12-finish-password" to previewDeletion.copy(step = DeleteAccountStep.Finish(canCancel = false, asksForProof = true)),
        "13-cancelled" to DeleteAccountUIState(DeleteAccountStep.Cancelled),
        "14-sign-in-lost" to DeleteAccountUIState(DeleteAccountStep.SignInLost),
        "15-data-left" to previewDeletion.copy(step = DeleteAccountStep.LocalData),
        "16-data-left-unreadable" to DeleteAccountUIState(DeleteAccountStep.LocalData),
        "17-removal-failed" to previewDeletion.copy(step = DeleteAccountStep.LocalDataFailed(removes = true)),
        "18-done-kept" to done(LocalDataEnd.Kept, isNow = true),
        "19-done-removed" to done(LocalDataEnd.Removed, isNow = true),
        "20-done-later" to done(LocalDataEnd.Removed, isNow = false),
        "21-browser" to google.copy(isBusy = true, browserCode = "47 82"),
        "22-earlier-data-left" to previewDeletion.copy(step = DeleteAccountStep.LocalData, otherSession = OtherSession.SignedIn),
        "23-earlier-data-unreadable" to DeleteAccountUIState(DeleteAccountStep.LocalData, otherSession = OtherSession.SignedIn),
        "24-earlier-removal-failed" to previewDeletion.copy(
            step = DeleteAccountStep.LocalDataFailed(removes = true),
            otherSession = OtherSession.SignedIn,
        ),
        "25-earlier-done" to done(LocalDataEnd.Removed, isNow = false).copy(otherSession = OtherSession.SignedIn),
        "26-shares" to previewDeletion.copy(shares = twoShares),
        "27-shares-unticked" to google.copy(shares = twoShares.copy(stops = false)),
        "28-shares-unknown" to previewDeletion.copy(shares = SharesOffer(shown = null)),
        "29-shares-changed" to previewDeletion.copy(step = finish, shares = twoShares, message = DeletionMessage.SharesChanged),
        "30-shares-not-stopped" to google.copy(step = finish, shares = twoShares, message = DeletionMessage.SharesNotStopped),
        "31-shares-settled" to previewDeletion.copy(step = finish, message = DeletionMessage.SharesSettled),
        "32-finish-shares-password" to previewDeletion.copy(
            step = finish.copy(asksForProof = true),
            removesLocalData = true,
            shares = twoShares,
        ),
        "33-deleted-elsewhere" to previewDeletion.copy(step = DeleteAccountStep.DeletedElsewhere),
        "34-deleted-elsewhere-remove-old-app" to previewDeletion.copy(
            step = DeleteAccountStep.DeletedElsewhere,
            overview = previewDeletion.overview?.copy(hasOldAppData = true),
            removesLocalData = true,
        ),
        "35-deleted-elsewhere-unreadable" to DeleteAccountUIState(DeleteAccountStep.DeletedElsewhere),
    )

    private val narrowStates = listOf(
        "01-google",
        "05-password-wrong",
        "11-finish-cancel-offline",
        "12-finish-password",
        "14-sign-in-lost",
        "22-earlier-data-left",
        "26-shares",
        "27-shares-unticked",
        "28-shares-unknown",
        "29-shares-changed",
        "30-shares-not-stopped",
        "31-shares-settled",
        "32-finish-shares-password",
        "34-deleted-elsewhere-remove-old-app",
    )

    @Test
    fun renderStates() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "delete") {
            states.forEach { (name, state) ->
                listOf(false to "light", true to "dark").forEach { (dark, theme) ->
                    render(phone("phone-$name-$theme.png")) { Phone(dark, state) }
                    render(PreviewRenderConfig("wide-$name-$theme.png", widthDp = 1000, heightDp = 760, density = 1f)) { Wide(dark, state) }
                }
            }
            narrowStates.forEach { name ->
                val state = states.getValue(name)
                render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 640)) { Phone(false, state) }
                render(phone("font200-$name.png").copy(fontScale = 2f, heightDp = 1600)) { Phone(false, state) }
            }
        }
    }

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 844, density = 1.5f)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: DeleteAccountUIState) = AppTheme(dark) {
        Scrim(Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                DeleteAccountContent(uiState = state, password = TextFieldState())
            }
        }
    }

    @Composable
    private fun Wide(dark: Boolean, state: DeleteAccountUIState) = AppTheme(dark) {
        Scrim(Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp).padding(24.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                DeleteAccountContent(uiState = state, password = TextFieldState("secret123"))
            }
        }
    }

    @Composable
    private fun Scrim(alignment: Alignment, content: @Composable () -> Unit) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                contentAlignment = alignment,
            ) { content() }
        }
    }
}
