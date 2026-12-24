package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.DarkTitles
import de.felixlf.gradingscale2.theme.LocalDarkTitles
import de.felixlf.gradingscale2.theme.areStatusBarIconsLight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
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

    @Composable
    private fun Bar(title: String?, status: String? = null, isTopOfScreen: Boolean = true) = EditingTopBar(
        title = title,
        context = "Editing rubric",
        layout = AdaptiveLayout.Phone,
        status = status,
        isTopOfScreen = isTopOfScreen,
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
