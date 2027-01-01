package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNotice
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.features.account.setup.FirstSyncContent
import de.felixlf.gradingscale2.features.account.setup.GettingDataCard
import de.felixlf.gradingscale2.features.account.setup.PlaceholderCards
import de.felixlf.gradingscale2.features.account.setup.SignInOfferCard
import de.felixlf.gradingscale2.features.account.setup.previewBothHaveData
import de.felixlf.gradingscale2.features.account.setup.previewOtherAccount
import de.felixlf.gradingscale2.features.account.setup.previewProgress
import de.felixlf.gradingscale2.features.account.setup.previewProgressWithoutTotals
import de.felixlf.gradingscale2.features.account.setup.previewStudentDataTerms
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test

/** PNGs of every state of the first sync window and of its two cards; renders only when PREVIEW_OUTPUT_DIR is set. */
class FirstSyncPreviewRenderTest {
    private fun state(step: FirstSyncStep) = FirstSyncUIState(step)

    private val states = mapOf(
        "01-both" to state(previewBothHaveData),
        "02-both-account-only" to state(previewBothHaveData.copy(usesAccountOnly = true)),
        "03-both-asked-again" to state(previewBothHaveData.copy(isAskedAgain = true)),
        "04-both-sign-out-failed" to state(previewBothHaveData).copy(hasSignOutFailed = true),
        "05-both-busy" to state(previewBothHaveData).copy(isBusy = true),
        "06-other-account" to state(previewOtherAccount),
        "07-other-account-replace" to state(previewOtherAccount.copy(replaces = true)),
        "08-other-account-nothing-unsent" to
            state(previewOtherAccount.copy(question = previewOtherAccount.question.copy(unsentChanges = 0))),
        "09-progress" to state(previewProgress),
        "10-progress-no-totals" to state(previewProgressWithoutTotals),
        "11-offline" to state(FirstSyncStep.NothingChanged(SetupObstacle.Offline)),
        "12-try-later" to state(FirstSyncStep.NothingChanged(SetupObstacle.TryLater)),
        "13-paused" to state(FirstSyncStep.NothingChanged(SetupObstacle.Paused(SyncPause.APP_TOO_OLD))),
        "17-terms" to state(previewStudentDataTerms),
        "18-terms-busy" to state(previewStudentDataTerms.copy(isAskedAgain = true)).copy(isBusy = true),
    )

    private val cards = mapOf<String, @Composable () -> Unit>(
        "14-card-sign-in" to { SignInOfferCard() },
        "15-card-getting" to {
            GettingDataCard(FirstSyncNotice.Getting(done = 12, total = 40, isDownload = true))
            PlaceholderCards()
        },
        "16-card-getting-no-total" to {
            GettingDataCard(FirstSyncNotice.Getting(done = null, total = null, isDownload = false))
            PlaceholderCards()
        },
    )

    private val narrowStates = listOf("01-both", "06-other-account", "09-progress", "11-offline", "17-terms")

    @Test
    fun renderStates() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "first-sync") {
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
            cards.forEach { (name, card) ->
                listOf(false to "light", true to "dark").forEach { (dark, theme) ->
                    render(phone("phone-$name-$theme.png").copy(heightDp = 500)) { Screen(dark, card) }
                }
                render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 640)) { Screen(false, card) }
                render(phone("font200-$name.png").copy(fontScale = 2f, heightDp = 900)) { Screen(false, card) }
            }
        }
    }

    @Test
    fun renderTermsInTheOtherLanguages() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "first-sync") {
            inGermanAndSpanish { language ->
                render(phone("phone-17-terms-$language-light.png").copy(density = 2f)) { Phone(false, states.getValue("17-terms")) }
                val large = phone("font200-17-terms-$language.png").copy(fontScale = 2f, heightDp = 1600)
                render(large) { Phone(false, states.getValue("17-terms")) }
            }
        }
    }

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 844, density = 1.5f)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: FirstSyncUIState) = AppTheme(dark) {
        Scrim(Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                FirstSyncContent(state)
            }
        }
    }

    @Composable
    private fun Wide(dark: Boolean, state: FirstSyncUIState) = AppTheme(dark) {
        Scrim(Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp).padding(24.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                FirstSyncContent(state)
            }
        }
    }

    @Composable
    private fun Screen(dark: Boolean, card: @Composable () -> Unit) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { card() }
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
