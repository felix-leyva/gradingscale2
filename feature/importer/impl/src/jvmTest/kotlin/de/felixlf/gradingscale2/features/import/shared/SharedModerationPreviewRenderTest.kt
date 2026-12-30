package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.shared.ModerationLists
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

/** PNGs of the list with hidden items and of "Hidden and blocked" (#298); renders only when PREVIEW_OUTPUT_DIR is set. */
class SharedModerationPreviewRenderTest {
    private val blocked = SharedScreenState(
        part = ImportPart.Rubrics,
        country = "DE",
        shared = SharedImportUIState(
            list = SharedListState.Results(SharedPreviewData.rubricEntries, hiddenCount = 1),
            moderation = SharedPreviewData.moderation,
        ),
    )
    private val allHidden = blocked.copy(
        shared = blocked.shared.copy(list = SharedListState.Results(persistentListOf(), hiddenCount = 3)),
    )
    private val lists = mapOf(
        "filled" to SharedPreviewData.moderation,
        "empty" to ModerationLists(),
        "failed" to SharedPreviewData.moderation.copy(hasFailed = true),
    )

    @Composable
    private fun Screen(dark: Boolean, content: @Composable () -> Unit) = AppTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }

    @Composable
    private fun ImportList(state: SharedScreenState, layout: AdaptiveLayout) = SharedImportContent(
        state = state,
        layout = layout,
        callbacks = SharedScreenCallbacks(onSharingRules = {}, onHiddenAndBlocked = {}),
    )

    /** The dialog by hand: windows do not render headlessly. */
    @Composable
    private fun Dialog(lists: ModerationLists) = Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 560.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            HiddenAndBlockedDialogContent(lists, onCommand = {}, onDone = {})
        }
    }

    @Test
    fun renderModeration() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "moderation") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                listOf("after-blocking" to blocked, "all-hidden" to allHidden).forEach { (name, state) ->
                    render(PreviewRenderConfig("phone-06-$name-$theme.png", 360, 780, 2f)) {
                        Screen(dark) { ImportList(state, AdaptiveLayout.Phone) }
                    }
                    render(PreviewRenderConfig("desktop-16-$name-$theme.png", 1280, 800, 1f)) {
                        Screen(dark) { ImportList(state, AdaptiveLayout.Desktop) }
                    }
                }
                lists.forEach { (name, shown) ->
                    render(PreviewRenderConfig("phone-07-list-$name-$theme.png", 360, 780, 2f)) {
                        Screen(dark) { HiddenAndBlockedScreen(shown, onCommand = {}, onBack = {}) }
                    }
                    render(PreviewRenderConfig("desktop-17-list-$name-$theme.png", 1280, 800, 1f)) { Screen(dark) { Dialog(shown) } }
                }
            }
            render(PreviewRenderConfig("font130-06-after-blocking.png", 360, 780, 2f, fontScale = 1.3f)) {
                Screen(false) { ImportList(blocked, AdaptiveLayout.Phone) }
            }
            render(PreviewRenderConfig("font130-07-list.png", 360, 780, 2f, fontScale = 1.3f)) {
                Screen(false) { HiddenAndBlockedScreen(SharedPreviewData.moderation, onCommand = {}, onBack = {}) }
            }
            render(PreviewRenderConfig("font200-07-list.png", 320, 1000, 2f, fontScale = 2f)) {
                Screen(true) { HiddenAndBlockedScreen(SharedPreviewData.moderation, onCommand = {}, onBack = {}) }
            }
        }
    }
}
