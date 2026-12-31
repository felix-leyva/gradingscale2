package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertTrue

private const val SNACKBAR = "snackbar"

/** The navigation leaves the top and side insets to the class: only the title's colour may lie under the bars. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ClassInsetsTest {
    private val insets = object : PlatformWindowInsets {
        override val systemBars: PlatformInsets = PlatformInsets(left = 48, top = 24, right = 20)
    }

    @Test
    fun `On the phone arrow, content and snackbar stay clear of the bars`() = runWith(width = 640, content = {
        ClassPhoneContent(
            uiState = ClassesPreviewData.classNineB,
            onCommand = {},
            onBack = {},
            onMoreActions = {},
            onOpenStudent = {},
            onOpenEvaluation = {},
            snackbarHost = { Box(Modifier.testTag(SNACKBAR).fillMaxWidth().height(48.dp)) },
        )
    }) {
        assertArrowAndContentClear()
        val snackbar = onNodeWithTag(SNACKBAR).getUnclippedBoundsInRoot()
        assertTrue(snackbar.left >= 48.dp && snackbar.right <= 620.dp, "The snackbar is at $snackbar")
    }

    @Test
    fun `The wide class route stays clear of the bars`() = runWith(width = 900, content = {
        ClassRouteDesktopContent(
            uiState = ClassesPreviewData.classNineB,
            onBack = {},
            onCommand = {},
            onExportGrades = {},
            onCopyToNewClass = {},
            onOpenStudent = {},
            onOpenEvaluation = {},
        )
    }) { assertArrowAndContentClear() }

    private fun ComposeUiTest.assertArrowAndContentClear() {
        val arrow = onNodeWithContentDescription("Back to classes").getUnclippedBoundsInRoot()
        assertTrue(arrow.left >= 48.dp && arrow.top >= 24.dp, "The arrow is at $arrow")
        val contentLeft = onNodeWithText("Class name").getUnclippedBoundsInRoot().left
        assertTrue(contentLeft >= (48 + 16).dp, "The content starts at $contentLeft")
    }

    private fun runWith(width: Int, content: @Composable () -> Unit, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = width, height = 800) {
            setContent {
                CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                    AppTheme { content() }
                }
            }
            waitForIdle()
            check()
        }
}
