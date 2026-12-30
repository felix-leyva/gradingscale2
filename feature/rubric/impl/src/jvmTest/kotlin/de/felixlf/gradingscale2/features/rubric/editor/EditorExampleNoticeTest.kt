package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test

/** An example of the app says in the editor that it is not official (#350). The PNGs need PREVIEW_OUTPUT_DIR. */
@OptIn(ExperimentalTestApi::class)
class EditorExampleNoticeTest {
    @Composable
    private fun Basics(uiState: EditRubricUIState, layout: CriteriaTreeLayout, dark: Boolean = false) = AppTheme(darkTheme = dark) {
        Surface {
            EditRubricBasics(
                uiState = uiState,
                showsMenu = layout == CriteriaTreeLayout.Desktop,
                isScalePickerOpen = false,
                callbacks = EditRubricCallbacks(),
            )
        }
    }

    private fun onBothLayouts(uiState: EditRubricUIState, check: ComposeUiTest.() -> Unit) = CriteriaTreeLayout.entries.forEach { layout ->
        runDesktopComposeUiTest(width = 440, height = 800) {
            setContent { Basics(uiState, layout) }
            waitForIdle()
            check()
        }
    }

    @Test
    fun `An example carries the notice`() = onBothLayouts(EditRubricPreviewData.example()) {
        onNodeWithText(NOTICE, substring = true).assertIsDisplayed()
    }

    @Test
    fun `A rubric of the teacher does not`() = onBothLayouts(EditRubricPreviewData.state()) {
        onNodeWithText(NOTICE, substring = true).assertDoesNotExist()
    }

    @Test
    fun renderNotice() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "example-notice") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                render(PreviewRenderConfig("phone-$theme.png", 390, 420, 2f)) {
                    Basics(EditRubricPreviewData.example(), CriteriaTreeLayout.Phone, dark)
                }
                render(PreviewRenderConfig("desktop-$theme.png", 440, 420, 2f)) {
                    Basics(EditRubricPreviewData.example(), CriteriaTreeLayout.Desktop, dark)
                }
            }
        }
    }

    private companion object {
        const val NOTICE = "It is not an official document"
    }
}
