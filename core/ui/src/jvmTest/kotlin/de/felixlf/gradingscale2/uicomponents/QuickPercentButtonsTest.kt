package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class QuickPercentButtonsTest {
    private val clicks = mutableListOf<QuickPercent>()
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun runButtons(selected: QuickPercent?, isCompact: Boolean = false, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            AppTheme {
                QuickPercentButtons(
                    selected = selected,
                    contentDescription = { "Set to $it" },
                    onClick = clicks::add,
                    modifier = Modifier.width(if (isCompact) 124.dp else 320.dp),
                    isCompact = isCompact,
                )
            }
        }
        waitForIdle()
        check()
    }

    private fun ComposeUiTest.full() = onNodeWithContentDescription("Set to 100%")

    private fun ComposeUiTest.zero() = onNodeWithContentDescription("Set to 0%")

    @Test
    fun `each button says its value, that it is a button and whether it is chosen`() {
        runButtons(selected = QuickPercent.Zero) {
            full().assert(isButton).assertIsNotSelected()
            zero().assert(isButton).assertIsSelected()
        }
        runButtons(selected = null) {
            full().assertIsNotSelected()
            zero().assertIsNotSelected()
        }
    }

    @Test
    fun `a click names its value, also on the chosen one`() = runButtons(selected = QuickPercent.Full) {
        zero().performClick()
        full().performClick()
        waitForIdle()
        assertEquals(listOf(QuickPercent.Zero, QuickPercent.Full), clicks)
    }

    @Test
    fun `they are large enough for a finger unless compact`() = runButtons(selected = null) {
        full().assertHeightIsAtLeast(48.dp)
        zero().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `compact ones stand side by side in the narrowest column header`() = runButtons(selected = null, isCompact = true) {
        assertEquals(full().getUnclippedBoundsInRoot().top, zero().getUnclippedBoundsInRoot().top)
    }
}
