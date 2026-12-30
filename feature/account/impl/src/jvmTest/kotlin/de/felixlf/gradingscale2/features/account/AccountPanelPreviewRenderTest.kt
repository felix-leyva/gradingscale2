package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.panel.PanelLookCard
import de.felixlf.gradingscale2.entities.features.account.panel.PanelSignOut
import de.felixlf.gradingscale2.entities.features.account.panel.PanelStateCard
import de.felixlf.gradingscale2.features.account.panel.AccountPanelContent
import de.felixlf.gradingscale2.features.account.panel.PanelLinks
import de.felixlf.gradingscale2.features.account.panel.previewPanel
import de.felixlf.gradingscale2.features.account.panel.previewPanelExpired
import de.felixlf.gradingscale2.features.account.panel.previewPanelToLookAt
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.SidePanelSurface
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

/** PNGs of the account panel; renders only when PREVIEW_OUTPUT_DIR is set. */
class AccountPanelPreviewRenderTest {
    private val states = mapOf(
        "synced" to previewPanel(),
        "look" to previewPanelToLookAt(),
        "offline" to previewPanel(PanelStateCard.Offline(waitingChanges = 5)),
        "syncing" to previewPanel(PanelStateCard.Syncing(waitingChanges = 12)).copy(isSyncing = true),
        "paused" to previewPanel(PanelStateCard.Paused),
        "not-started" to previewPanel(PanelStateCard.NotStarted),
        "email" to previewPanel(PanelStateCard.EmailNotConfirmed),
        "update" to previewPanel(PanelStateCard.UpdateNeeded(waitingChanges = 4)),
        "deletion" to previewPanel(PanelStateCard.DeletionOpen).copy(canDeleteAccount = false),
        "expired" to previewPanelExpired(),
        "offline-look" to previewPanel(PanelStateCard.Offline(waitingChanges = 1)).copy(
            look = PanelLookCard(count = 4, saysSynced = false, isAboutOtherDevice = true),
        ),
        "sign-out" to previewPanel().copy(signOut = PanelSignOut()),
        "sign-out-failed" to previewPanel(PanelStateCard.Synced(3.minutes)).copy(signOut = PanelSignOut(hasFailed = true)),
    )

    @Test
    fun renderPanel() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "panel") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    val content: @Composable (PaddingValues) -> Unit = { padding ->
                        AccountPanelContent(state, padding, PanelLinks(onMySharedItems = {}, onUpdate = {}))
                    }
                    val wide: @Composable (PaddingValues) -> Unit = { padding ->
                        AccountPanelContent(state, padding, PanelLinks(onMySharedItems = {}, onUpdate = {}), isWide = true)
                    }
                    render(PreviewRenderConfig("phone-$name-$theme.png", widthDp = 390, heightDp = 844, density = 1.5f)) {
                        Sheet(dark, content)
                    }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", widthDp = 500, heightDp = 760, density = 1f)) {
                        Panel(dark, wide)
                    }
                }
                val small = PreviewRenderConfig("small-320-$name.png", widthDp = 320, heightDp = 640, density = 1.5f)
                render(small) { Sheet(dark = false) { AccountPanelContent(state, it, PanelLinks(onMySharedItems = {})) } }
                val large = PreviewRenderConfig("font200-$name.png", widthDp = 390, heightDp = 1800, fontScale = 2f, density = 1f)
                render(large) { Sheet(dark = false) { AccountPanelContent(state, it, PanelLinks(onMySharedItems = {})) } }
            }
        }
    }

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Sheet(dark: Boolean, body: @Composable (PaddingValues) -> Unit) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Box(Modifier.padding(top = 24.dp)) { body(PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp)) }
                }
            }
        }
    }

    @Composable
    private fun Panel(dark: Boolean, body: @Composable (PaddingValues) -> Unit) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.BottomStart) {
                SidePanelSurface(title = "Account", modifier = Modifier.width(420.dp)) { body(PaddingValues(20.dp)) }
            }
        }
    }
}
