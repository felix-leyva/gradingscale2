package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

private const val RAIL = "rail"
private const val WIDTH = 80
private const val STATUS_BAR = 24

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class RailDividerTest {
    private val insets = object : PlatformWindowInsets {
        override val systemBars = PlatformInsets(top = STATUS_BAR)
    }

    /** Over a clock the line reads as a fault (#282). */
    @Test
    fun `The line of the rail starts below the status bar`() = runDesktopComposeUiTest(width = 200, height = 300) {
        var line = Color.Unspecified
        setContent {
            CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                AppTheme {
                    line = MaterialTheme.colorScheme.outlineVariant
                    val tagged = Modifier.testTag(RAIL)
                    RailSurface(width = WIDTH.dp, containerColor = Color.White, startInsets = WindowInsets(0), modifier = tagged) {}
                }
            }
        }

        val pixels = onNodeWithTag(RAIL).captureToImage().toPixelMap()

        val lineColumn = WIDTH - 1
        assertEquals(Color.White, pixels[lineColumn, STATUS_BAR - 1])
        assertEquals(line, pixels[lineColumn, STATUS_BAR])
    }
}
