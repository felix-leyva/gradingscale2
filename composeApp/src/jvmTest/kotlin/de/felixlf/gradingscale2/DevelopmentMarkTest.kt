package de.felixlf.gradingscale2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DevelopmentMarkTest {
    @Test
    fun `it takes no click and says nothing to a screen reader`() = runComposeUiTest {
        var clicks = 0
        setContent {
            AppTheme {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().testTag("screen").clickable { clicks++ })
                    DevelopmentMark(Modifier.align(Alignment.TopCenter))
                }
            }
        }

        onNodeWithTag("screen").performTouchInput {
            down(Offset(x = centerX, y = 5f))
            up()
        }

        runOnIdle { assertEquals(1, clicks) }
        onAllNodesWithText(DEVELOPMENT_WORD).assertCountEquals(0)
    }

    @Test
    fun `only development says so in the title`() {
        assertEquals("Grading Scale", appTitle(isDevelopment = false))
        assertEquals("Grading Scale · Development", appTitle(isDevelopment = true))
    }
}
