package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.DarkTitles
import de.felixlf.gradingscale2.theme.LocalDarkTitles
import de.felixlf.gradingscale2.theme.areStatusBarIconsLight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val STATUS_BAR = 28
private const val TITLE_BAR = "title bar"
private const val LONG_NAME = "Spanish oral exam of the first term, all classes of year 9, with the exchange students from Madrid"

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class EditingTopBarTest {
    private lateinit var darkTitles: DarkTitles

    @Test
    fun `The name is the heading, the context and the status are text`() = runWith({ Bar(title = "Oral exam", status = "Saved") }) {
        onAllNodes(isHeading()).assertCountEquals(1)
        onNodeWithText("Oral exam").assertIsDisplayed().assert(isHeading())
        onNodeWithText("Editing rubric").assertIsDisplayed()
        onNodeWithText("· Saved").assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun `An empty name says that it is missing`() = runWith({ Bar(title = " ") }) {
        onNodeWithText("Name missing").assertIsDisplayed().assert(isHeading())
    }

    @Test
    fun `Without a name the context is the heading`() = runWith({ Bar(title = null) }) {
        onAllNodes(isHeading()).assertCountEquals(1)
        onNodeWithText("Editing rubric").assert(isHeading())
        onNodeWithText("Name missing").assertDoesNotExist()
    }

    @Test
    fun `The status bar icons turn back when the title leaves`() {
        var isEditing by mutableStateOf(false)
        runWith({ if (isEditing) Bar(title = "Oral exam") }) {
            assertFalse(darkTitles.isAnyShown)
            isEditing = true
            waitForIdle()
            assertTrue(darkTitles.isAnyShown)
            isEditing = false
            waitForIdle()
            assertFalse(darkTitles.isAnyShown)
        }
    }

    @Test
    fun `The status bar icons stay light when one editor replaces another`() {
        var titles by mutableStateOf(listOf("Oral exam"))
        runWith({ Column { titles.forEach { key(it) { Bar(title = it) } } } }) {
            titles = listOf("Oral exam", "Oral exam (copy)")
            waitForIdle()
            titles = listOf("Oral exam (copy)")
            waitForIdle()
            assertTrue(darkTitles.isAnyShown)
            titles = emptyList()
            waitForIdle()
            assertFalse(darkTitles.isAnyShown)
        }
    }

    @Test
    fun `The title of a pane does not touch the status bar`() = runWith({ Bar(title = "9b", isTopOfScreen = false) }) {
        assertEquals(false, darkTitles.isAnyShown)
    }

    /**
     * Only the decision, read inside a sheet. No test here notices when [AppModalBottomSheet] no longer calls
     * StatusBarIcons, or when the icons are wrong after the phone was turned: both need a real Android window, which the
     * host tests of this repository do not have (no Robolectric). They are steps of the device test of issue #68.
     */
    @Test
    fun `A sheet has the icons of the title behind it, not of its own colour`() {
        var isEditing by mutableStateOf(true)
        var isLightInSheet: Boolean? = null
        runWith({
            // Before the title, as after a restart: the sheet must also follow a title that comes later.
            AppModalBottomSheet(onDismissRequest = {}) { isLightInSheet = areStatusBarIconsLight() }
            if (isEditing) Bar(title = "Oral exam")
        }) {
            assertEquals(true, isLightInSheet)
            isEditing = false
            waitForIdle()
            assertEquals(false, isLightInSheet)
        }
    }

    @Test
    fun `The icons are always light in the dark theme`() {
        var isLight: Boolean? = null
        runWith({ isLight = areStatusBarIconsLight() }, darkTheme = true) { assertEquals(true, isLight) }
    }

    @Test
    fun `With little room above the keyboard the name stays in one line`() = listOf(1f, 2f).forEach { fontScale ->
        runWith({ BelowStatusBar(fontScale) { Bar(title = LONG_NAME, status = "Saved", room = KeyboardRoom.Short) } }) {
            onNodeWithText(LONG_NAME).assertIsDisplayed().assert(isHeading())
            onNodeWithText("Editing rubric").assertDoesNotExist()
            onNodeWithText("· Saved").assertDoesNotExist()
            assertEquals(STATUS_BAR.dp + 48.dp, onNodeWithTag(TITLE_BAR).getUnclippedBoundsInRoot().height, "$fontScale")
        }
    }

    @Test
    fun `Without room above the keyboard only the colour behind the status bar stays`() =
        runWith({ BelowStatusBar { Bar(title = "Oral exam", status = "Saved", room = KeyboardRoom.FieldOnly) } }) {
            onNodeWithText("Oral exam").assertDoesNotExist()
            assertEquals(STATUS_BAR.dp, onNodeWithTag(TITLE_BAR).getUnclippedBoundsInRoot().height)
            assertTrue(darkTitles.isAnyShown, "the icons stay light")
        }

    /** One pixel is one dp. */
    @Composable
    private fun BelowStatusBar(fontScale: Float = 1f, content: @Composable () -> Unit) {
        val insets = object : PlatformWindowInsets {
            override val systemBars = PlatformInsets(top = STATUS_BAR)
        }
        CompositionLocalProvider(
            LocalPlatformWindowInsets provides insets,
            LocalDensity provides Density(1f, fontScale),
            content = content,
        )
    }

    @Composable
    private fun Bar(
        title: String?,
        status: String? = null,
        isTopOfScreen: Boolean = true,
        room: KeyboardRoom = KeyboardRoom.Full,
    ) = EditingTopBar(
        title = title,
        context = "Editing rubric",
        layout = AdaptiveLayout.Phone,
        modifier = Modifier.testTag(TITLE_BAR),
        status = status,
        isTopOfScreen = isTopOfScreen,
        room = room,
    )

    private fun runWith(content: @Composable () -> Unit, darkTheme: Boolean = false, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            AppTheme(darkTheme = darkTheme) {
                darkTitles = LocalDarkTitles.current
                content()
            }
        }
        waitForIdle()
        check()
    }
}
