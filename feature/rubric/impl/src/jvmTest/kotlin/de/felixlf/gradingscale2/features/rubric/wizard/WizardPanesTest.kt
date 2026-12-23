package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalContentWidth
import kotlin.test.Test

/**
 * The step body and the row must agree on the third pane: when only one of them sees the rail, the share preview is
 * neither beside the step nor inside it.
 */
@OptIn(ExperimentalTestApi::class)
class WizardPanesTest {
    @Test
    fun `Three panes in a 1280 dp window with the 80 dp rail`() = runWizard(contentWidth = 1280.dp - 80.dp) { assertThreePanes() }

    @Test
    fun `Three panes from 1196 dp`() = runWizard(contentWidth = 1196.dp) { assertThreePanes() }

    @Test
    fun `Two panes at 1195 dp although the window has room for three`() = runWizard(contentWidth = 1195.dp) {
        onNodeWithText("aside: false").assertIsDisplayed()
        onNodeWithText(ASIDE_TITLE).assertIsNotDisplayed()
    }

    private fun ComposeUiTest.assertThreePanes() {
        onNodeWithText("aside: true").assertIsDisplayed()
        onNodeWithText(ASIDE_TITLE).assertIsDisplayed()
    }

    private fun runWizard(contentWidth: Dp, block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1280, height = 800) {
        setContent {
            CompositionLocalProvider(LocalContentWidth provides contentWidth) {
                AppTheme {
                    DesktopWizardScaffold(
                        uiState = WizardPreviewData.state(WizardStep.Criteria),
                        onCommand = {},
                        modifier = Modifier.requiredWidth(contentWidth),
                    ) { bodyModifier, hasAside ->
                        Text(text = "aside: $hasAside", modifier = bodyModifier)
                    }
                }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val ASIDE_TITLE = "PREVIEW · SHARE OF THE FINAL GRADE"
    }
}
