package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListTopBarTest {
    private val trailing: @Composable () -> Unit = { Box(Modifier.size(48.dp).testTag(TRAILING)) }
    private val notice: @Composable (Modifier) -> Unit = { Box(it.fillMaxWidth().height(40.dp).testTag(NOTICE)) }
    private val action: @Composable () -> Unit = { Box(Modifier.size(width = 120.dp, height = 40.dp).testTag(ACTION)) }

    private fun runBar(
        extras: ListTopBarExtras?,
        width: Int = 390,
        windowHeight: Int = 844,
        fontScale: Float = 1f,
        layout: AdaptiveLayout = AdaptiveLayout.Phone,
        action: @Composable () -> Unit = {},
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 1280, height = 1000) {
        val windowInfo = object : WindowInfo {
            override val isWindowFocused = true
            override val containerSize = IntSize(width, windowHeight)
        }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale), LocalWindowInfo provides windowInfo) {
                AppTheme {
                    Column(Modifier.requiredWidth(width.dp)) {
                        val bar = @Composable { ListTopBar("Evaluations", layout, Modifier.testTag(BAR), action) }
                        if (extras == null) bar() else CompositionLocalProvider(LocalListTopBarExtras provides extras, bar)
                    }
                }
            }
        }
        waitForIdle()
        block()
    }

    private fun ComposeUiTest.boundsOf(tag: String) = onNodeWithTag(tag).getUnclippedBoundsInRoot()
    private fun ComposeUiTest.titleBounds() = onNodeWithText("Evaluations").getUnclippedBoundsInRoot()

    /** The numbers of the bar before it knew extras. */
    @Test
    fun withoutExtras_theBarIsOnlyTitleAndAction() = listOf(null, ListTopBarExtras()).forEach { extras ->
        runBar(extras, width = 1200, layout = AdaptiveLayout.Desktop, action = action) {
            assertEquals(65.dp, boundsOf(BAR).height)
            assertEquals(24.dp, titleBounds().left)
            assertEquals(1184.dp, boundsOf(ACTION).right)
            assertEquals(12.dp, boundsOf(ACTION).top)
        }
        runBar(extras, width = 390) {
            assertEquals(65.dp, boundsOf(BAR).height)
            assertEquals(16.dp, titleBounds().left)
            assertEquals(390.dp, boundsOf(BAR).width)
        }
    }

    @Test
    fun trailing_staysAtTheTopRightBesideTheTitle() = listOf(1f, 2f).forEach { fontScale ->
        listOf<@Composable () -> Unit>({}, action).forEach { shownAction ->
            runBar(ListTopBarExtras(trailing = trailing), width = 320, fontScale = fontScale, action = shownAction) {
                val button = boundsOf(TRAILING)
                assertEquals(312.dp, button.right)
                assertEquals(8.dp, button.top)
                assertTrue(titleBounds().right <= button.left, "${titleBounds()} $button")
                assertTrue(boundsOf(BAR).height >= 65.dp)
            }
        }
    }

    /** Else the action would move with the button, or be cut off. */
    @Test
    fun trailing_leavesTheActionAWholeLineOfItsOwn() = runBar(
        extras = ListTopBarExtras(trailing = trailing),
        width = 320,
        fontScale = 2f,
        action = action,
    ) {
        val shown = boundsOf(ACTION)
        assertEquals(120.dp, shown.width)
        assertTrue(shown.top >= titleBounds().bottom && shown.right <= boundsOf(TRAILING).left, "$shown")
    }

    @Test
    fun trailing_doesNotMakeTheBarHigher() = runBar(ListTopBarExtras(trailing = trailing)) {
        assertEquals(65.dp, boundsOf(BAR).height)
    }

    @Test
    fun notice_standsBelowTheDividerWithMargins_atMost840Wide() = listOf(390 to 358.dp, 1200 to 840.dp).forEach { (width, shown) ->
        runBar(ListTopBarExtras(notice = notice), width = width) {
            assertEquals(81.dp, boundsOf(NOTICE).top)
            assertEquals(16.dp, boundsOf(NOTICE).left)
            assertEquals(shown, boundsOf(NOTICE).width)
            assertEquals((65 + 16 + 40 + 16).dp, boundsOf(BAR).height)
        }
    }

    /** The height of the window decides alone; large text makes the notice shorter instead (SignInExpiredNoticeTest). */
    @Test
    fun notice_isHiddenOnlyInAWindowLowerThan480() = listOf(1f, 2f).forEach { fontScale ->
        listOf(479 to false, 480 to true).forEach { (height, isShown) ->
            runBar(ListTopBarExtras(notice = notice), windowHeight = height, fontScale = fontScale) {
                if (isShown) onNodeWithTag(NOTICE).assertExists() else onNodeWithTag(NOTICE).assertDoesNotExist()
            }
        }
    }

    @Test
    fun aNoticeThatDrawsNothing_takesNoRoom() = runBar(ListTopBarExtras(notice = {})) {
        assertEquals(65.dp, boundsOf(BAR).height)
    }

    private companion object {
        const val BAR = "bar"
        const val TRAILING = "trailing"
        const val NOTICE = "notice"
        const val ACTION = "action"
    }
}
