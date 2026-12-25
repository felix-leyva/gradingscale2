package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_cancel_cd
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertTrue

/** The navigation leaves the top and side insets to the wizard: only the title's colour may lie under the bars. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class WizardInsetsTest {
    private val insets = object : PlatformWindowInsets {
        override val systemBars: PlatformInsets = PlatformInsets(left = 48, top = 24, right = 48)
    }

    @Test
    fun `On the phone cross, content, message and footer stay clear of the bars`() =
        assertClear(CriteriaTreeLayout.Phone, width = 640, firstContent = "Criteria and weights", lastButton = "Next")

    @Test
    fun `On the desktop cross, content, message and footer stay clear of the bars`() =
        assertClear(CriteriaTreeLayout.Desktop, width = 1000, firstContent = "Basics", lastButton = "Next: Levels")

    private fun assertClear(layout: CriteriaTreeLayout, width: Int, firstContent: String, lastButton: String) =
        runDesktopComposeUiTest(width = width, height = 800) {
            var closeDescription = ""
            setContent {
                closeDescription = stringResource(Res.string.rubric_wizard_cancel_cd)
                CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                    AppTheme {
                        val snackbarHostState = remember { SnackbarHostState() }
                        LaunchedEffect(Unit) { snackbarHostState.showSnackbar(MESSAGE) }
                        CreateRubricContent(
                            uiState = WizardPreviewData.state(WizardStep.Criteria),
                            layout = layout,
                            overlay = null,
                            onCommand = {},
                            onOverlayChange = {},
                            snackbarHostState = snackbarHostState,
                        )
                    }
                }
            }
            mainClock.advanceTimeBy(500)
            val cross = onNodeWithContentDescription(closeDescription).getUnclippedBoundsInRoot()
            assertTrue(cross.left >= 48.dp && cross.top >= 24.dp, "The cross is at $cross")
            val contentLeft = onNodeWithText(firstContent).getUnclippedBoundsInRoot().left
            assertTrue(contentLeft >= (48 + 16).dp, "The content starts at $contentLeft")
            val messageLeft = onNodeWithText(MESSAGE).getUnclippedBoundsInRoot().left
            assertTrue(messageLeft >= (48 + 16).dp, "The message starts at $messageLeft")
            val footerRight = onNodeWithText(lastButton).getUnclippedBoundsInRoot().right
            assertTrue(footerRight <= (width - 48 - 16).dp, "The footer ends at $footerRight")
        }

    private companion object {
        const val MESSAGE = "Couldn't save"
    }
}
