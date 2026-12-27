package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.sharing.ShareBlocker
import de.felixlf.gradingscale2.entities.features.sharing.ShareDetails
import de.felixlf.gradingscale2.entities.features.sharing.ShareNotice
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedTextPlace
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlin.test.Test

/** PNGs of the share window's states; renders only when PREVIEW_OUTPUT_DIR is set. */
class SharePreviewRenderTest {
    private val states: Map<String, ShareUIState> = mapOf(
        "22-rubric-form" to SharePreviewData.rubricForm(),
        "23-not-signed-in" to SharePreviewData.rubricForm(notice = ShareNotice.SignedOut),
        "24-offline" to SharePreviewData.rubricForm(error = SharingError.Unreachable),
        "form-sending" to SharePreviewData.rubricForm(isSending = true),
        "form-blocked-word" to SharePreviewData.rubricForm(error = SharingError.BlockedWord("Shit", SharedTextPlace.Rubric)),
        "form-expired" to SharePreviewData.rubricForm(notice = ShareNotice.SignInExpired),
        "form-subject-too-long" to SharePreviewData.rubricForm(error = SharingError.Invalid(ShareProblem.Subject)),
        "form-too-soon" to SharePreviewData.rubricForm(error = SharingError.TooSoon),
        "21-scale-form-no-country" to ShareUIState.Form(
            itemName = "German grades 1–6",
            isRubric = false,
            details = ShareDetails(name = "German grades 1–6"),
        ),
        "25-online" to ShareUIState.Done("Oral exam, year 9", "DE", isRubric = true, waitsForReview = false),
        "43-waits-for-review" to ShareUIState.Done("Oral exam, year 9", "DE", isRubric = true, waitsForReview = true),
        "blocked-draft" to ShareUIState.Blocked(ShareBlocker.Draft),
    )

    @Test
    fun renderWindow() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-$theme.png")) { Phone(dark, state) }
                    render(desktop("desktop-$name-$theme.png")) { Desktop(dark, state) }
                }
            }
            listOf("23-not-signed-in", "24-offline", "43-waits-for-review").forEach { name ->
                val state = states.getValue(name)
                render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 1200)) { Phone(false, state) }
                render(phone("font200-$name.png").copy(heightDp = 1800, fontScale = 2f)) { Phone(false, state) }
            }
        }
    }

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 960, density = 1.5f)

    private fun desktop(filename: String) = PreviewRenderConfig(filename, widthDp = 1000, heightDp = 900, density = 1f)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: ShareUIState) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    ShareContent(uiState = state, layout = AdaptiveLayout.Phone, onSignIn = {})
                }
            }
        }
    }

    @Composable
    private fun Desktop(dark: Boolean, state: ShareUIState) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(24.dp).widthIn(max = 560.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    ShareContent(uiState = state, layout = AdaptiveLayout.Desktop)
                }
            }
        }
    }
}
