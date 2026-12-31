package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertTrue

/** The value of a row never runs into its title (#421): "Meine geteilten Inhalte2" at 130 % text. */
@OptIn(ExperimentalTestApi::class)
class WindowLinkRowTest {
    private var width by mutableStateOf(0)

    @Test
    fun theValueKeepsItsDistance_orTakesTheNextLine() = runDesktopComposeUiTest(width = 600, height = 400) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.3f)) {
                AppTheme {
                    Box(Modifier.width(width.dp).wrapContentHeight()) {
                        WindowLinkRow(Icons.Outlined.IosShare, TITLE, "2", onClick = {})
                    }
                }
            }
        }
        var besides = 0
        // Every width, as the two touch only where they just fit.
        (280..480).forEach { dp ->
            width = dp
            waitForIdle()
            val title = onNodeWithText(TITLE, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val value = onNodeWithText("2", useUnmergedTree = true).getUnclippedBoundsInRoot()
            if (value.top < title.bottom) {
                besides++
                assertTrue(value.left - title.right >= 8.dp, "$dp: title ends at ${title.right}, value starts at ${value.left}")
            }
        }
        assertTrue(besides > 0, "The value never stood beside the title")
    }

    private companion object {
        const val TITLE = "Meine geteilten Inhalte"
    }
}
