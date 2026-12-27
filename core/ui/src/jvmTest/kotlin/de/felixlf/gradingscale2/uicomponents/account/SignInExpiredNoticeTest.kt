package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SignInExpiredNoticeTest {
    private var signIns = 0

    private fun runNotice(windowHeight: Int, fontScale: Float, width: Int = 358, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 800, height = 1000) {
            val windowInfo = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize = IntSize(390, windowHeight)
            }
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale), LocalWindowInfo provides windowInfo) {
                    AppTheme {
                        Column(Modifier.requiredWidth(width.dp)) {
                            SignInExpiredNotice(onSignInAgain = { signIns++ }, modifier = Modifier.testTag(NOTICE))
                        }
                    }
                }
            }
            waitForIdle()
            block()
        }

    @Test
    fun theWholeNotice_needs480DpForEachStepOfTheText() = listOf(
        Triple(480, 1f, true),
        Triple(479, 1f, false),
        Triple(844, 1.3f, true),
        Triple(960, 2f, true),
        Triple(959, 2f, false),
        Triple(844, 2f, false),
    ).forEach { (height, fontScale, isWhole) ->
        runNotice(height, fontScale) {
            onNodeWithText("Sync is paused").assertIsDisplayed()
            val body = onNodeWithText(BODY)
            if (isWhole) body.assertIsDisplayed() else body.assertDoesNotExist()
        }
    }

    @Test
    fun theCompactNotice_isOneLine_andWrapsRatherThanCuts() {
        runNotice(windowHeight = 479, fontScale = 1f) {
            assertTrue(onNodeWithTag(NOTICE).getUnclippedBoundsInRoot().height <= 64.dp)
        }
        runNotice(windowHeight = 640, fontScale = 2f, width = 288) {
            val button = onNodeWithText("Sign in again").assertIsDisplayed().getUnclippedBoundsInRoot()
            val notice = onNodeWithTag(NOTICE).getUnclippedBoundsInRoot()
            assertTrue(button.right <= notice.right && button.bottom <= notice.bottom, "$button in $notice")
            assertTrue(notice.height < 150.dp, "$notice")
        }
    }

    @Test
    fun theButton_standsAtTheEndOfAWideNotice() = listOf(1f, 2f).forEach { fontScale ->
        runNotice(windowHeight = 844, fontScale = fontScale, width = 790) {
            val button = onNodeWithText("Sign in again").getUnclippedBoundsInRoot()
            assertTrue(onNodeWithTag(NOTICE).getUnclippedBoundsInRoot().right - button.right < 32.dp, "$button")
        }
    }

    @Test
    fun bothNotices_leadToTheSignIn() = listOf(960, 959).forEachIndexed { index, height ->
        runNotice(height, fontScale = 2f) {
            onNodeWithText("Sign in again").performClick()
            assertEquals(index + 1, signIns)
        }
    }

    private companion object {
        const val NOTICE = "notice"
        const val BODY = "Your sign-in has expired. Your changes are safe on this device."
    }
}
