package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SHARE = "Share a copy"

/** The share button of the editor's title: only with sharing. PNGs only when PREVIEW_OUTPUT_DIR is set. */
@OptIn(ExperimentalTestApi::class)
class EditorShareRenderTest {
    private var shares = 0

    @Test
    fun phoneAndDesktop_haveAShareButton_onlyWithSharing() {
        listOf(CriteriaTreeLayout.Phone to 400, CriteriaTreeLayout.Desktop to 1280).forEach { (layout, width) ->
            runDesktopComposeUiTest(width = width, height = 900) {
                setContent { Editor(layout, onShare = { shares++ }) }
                onNodeWithContentDescription(SHARE).performClick()
            }
            runDesktopComposeUiTest(width = width, height = 900) {
                setContent { Editor(layout, onShare = null) }
                onNodeWithContentDescription(SHARE).assertDoesNotExist()
            }
        }
        assertEquals(2, shares)
    }

    @Test
    fun render() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                render(PreviewRenderConfig("editor-phone-$theme.png", widthDp = 390, heightDp = 640, density = 1.5f)) {
                    Editor(CriteriaTreeLayout.Phone, dark = dark, onShare = {})
                }
                render(PreviewRenderConfig("editor-desktop-$theme.png", widthDp = 1152, heightDp = 640, density = 1f)) {
                    Editor(CriteriaTreeLayout.Desktop, dark = dark, onShare = {})
                }
            }
        }
    }

    @Composable
    private fun Editor(layout: CriteriaTreeLayout, onShare: (() -> Unit)?, dark: Boolean = false) = AppTheme(darkTheme = dark) {
        val state = EditRubricPreviewData.state()
        EditRubricContent(
            uiState = state,
            layout = layout,
            isDescriptorMode = false,
            isEditingDescriptors = false,
            openCriterionId = null,
            isScalePickerOpen = false,
            canUseForEvaluation = state.canUseForEvaluation,
            callbacks = EditRubricCallbacks(onShare = onShare),
            snackbarHostState = remember { SnackbarHostState() },
            treeState = remember { CriteriaTreeState() },
        )
    }
}
