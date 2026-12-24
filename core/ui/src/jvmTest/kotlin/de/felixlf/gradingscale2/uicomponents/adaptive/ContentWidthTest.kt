package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** Phone or desktop is decided by what the navigation leaves, and by the window when there is no navigation. */
class ContentWidthTest {
    private data class Measured(val contentWidth: Dp, val layout: AdaptiveLayout)

    @Test
    fun `The width beside the navigation decides, not the window`() {
        assertEquals(Measured(839.dp, AdaptiveLayout.Phone), measure(windowWidth = 919, provided = 839.dp))
        assertEquals(Measured(840.dp, AdaptiveLayout.Desktop), measure(windowWidth = 920, provided = 840.dp))
        assertEquals(Measured(520.dp, AdaptiveLayout.Phone), measure(windowWidth = 1280, provided = 520.dp))
    }

    @Test
    fun `Without navigation the window decides`() {
        assertEquals(Measured(839.dp, AdaptiveLayout.Phone), measure(windowWidth = 839, provided = null))
        assertEquals(Measured(840.dp, AdaptiveLayout.Desktop), measure(windowWidth = 840, provided = null))
        assertEquals(Measured(840.dp, AdaptiveLayout.Desktop), measure(windowWidth = 840, provided = Dp.Unspecified))
    }

    /** A large phone on its side, and a desktop window made very low. */
    @Test
    fun `A window lower than 480 dp has the phone layout at any width`() {
        listOf(840, 997, 2560).forEach { width ->
            assertEquals(AdaptiveLayout.Phone, measure(width, provided = null, windowHeight = 479).layout, "$width")
            assertEquals(AdaptiveLayout.Desktop, measure(width, provided = null, windowHeight = 480).layout, "$width")
        }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun measure(windowWidth: Int, provided: Dp?, windowHeight: Int = 800): Measured {
        val windowInfo = object : WindowInfo {
            override val isWindowFocused = true
            override val containerSize = IntSize(windowWidth, windowHeight)
        }
        var measured: Measured? = null
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                    val read = @Composable { measured = Measured(currentContentWidth(), currentAdaptiveLayout()) }
                    if (provided == null) read() else CompositionLocalProvider(LocalContentWidth provides provided, content = read)
                }
            }
            waitForIdle()
        }
        return checkNotNull(measured)
    }
}
