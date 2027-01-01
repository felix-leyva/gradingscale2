package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CONTENT = "content"

/** A window that replaces another one must be there at once, and must say so only once it is on screen (#472). */
@OptIn(ExperimentalTestApi::class)
class WindowTakeoverTest {
    private var takeovers = 0

    private fun ComposeUiTest.show(layout: AdaptiveLayout, replaces: Boolean) {
        mainClock.autoAdvance = false
        val takeover: () -> Unit = { takeovers++ }
        setContent {
            CompositionLocalProvider(LocalWindowTakeover provides takeover.takeIf { replaces }) {
                AdaptiveModal(layout = layout, onDismissRequest = {}) {
                    Spacer(modifier = Modifier.fillMaxWidth().height(200.dp).testTag(CONTENT))
                }
            }
        }
    }

    private fun ComposeUiTest.frames(count: Int) = repeat(count) { mainClock.advanceTimeByFrame() }

    private fun ComposeUiTest.contentTop() = onNodeWithTag(CONTENT).getUnclippedBoundsInRoot().top

    @Test
    fun `A sheet that replaces a window stands open from the start and says so once`() = runComposeUiTest {
        show(AdaptiveLayout.Phone, replaces = true)
        val tops = mutableListOf(contentTop())
        assertEquals(0, takeovers, "the old window stays until this one is drawn")

        repeat(5) {
            frames(1)
            tops += contentTop()
        }
        mainClock.autoAdvance = true
        waitForIdle()
        tops += contentTop()

        assertEquals(1, tops.toSet().size, "no slide, in which the screen behind would show: $tops")
        assertEquals(1, takeovers)
    }

    @Test
    fun `A sheet that replaces nothing still slides in`() = runComposeUiTest {
        show(AdaptiveLayout.Phone, replaces = false)
        frames(2)
        val early = contentTop()
        mainClock.autoAdvance = true
        waitForIdle()

        assertTrue(early > contentTop(), "$early")
        assertEquals(0, takeovers)
    }

    @Test
    fun `A dialog that replaces a window says so too`() = runComposeUiTest {
        show(AdaptiveLayout.Desktop, replaces = true)
        frames(5)
        assertEquals(1, takeovers)
    }
}
