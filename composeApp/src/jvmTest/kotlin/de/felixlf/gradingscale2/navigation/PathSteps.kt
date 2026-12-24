package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput

/** What a user taps in the real app, as steps for the tests that follow a way through it. */
@OptIn(ExperimentalTestApi::class)
internal class PathSteps(private val app: NavTestApp, val test: ComposeUiTest) {
    val state: AppNavState get() = app.controller.state

    /** The mouse goes to the upper right corner: over an icon of a rail or bar its tooltip could cover the next thing to tap. */
    fun tap(node: SemanticsNodeInteraction) {
        node.performClick()
        test.waitForIdle()
        test.onAllNodes(isRoot()).onFirst().performMouseInput { moveTo(Offset(width - 1f, 0f)) }
        test.waitForIdle()
    }

    fun tapText(text: String) = tap(test.onNodeWithText(text))

    fun tapNamed(contentDescription: String) = tap(test.onNodeWithContentDescription(contentDescription))

    /** A tab of the bar or rail, with or without a visible label. */
    fun tabNode(name: String): SemanticsNodeInteraction =
        test.onNode(isSelectable() and (hasText(name) or hasContentDescription(name)) and !hasAnyAncestor(isDialog()))

    fun tapTab(name: String) = tap(tabNode(name))

    /** The system's Back. */
    fun back() = with(app.systemKeys) { test.pressBack() }

    /** Esc on a desktop; true when the screen took it itself instead of the window turning it into Back. */
    fun escape(): Boolean = with(app.systemKeys) { test.pressEscape() }

    /** Changes the place without a tap, where the way there is not what is tested. */
    fun go(change: AppNavController.() -> Unit) = with(app) { test.navigate(change) }

    fun letPass(millis: Long) = with(app) { test.letPass(millis) }

    fun resizeWindow(widthDp: Int, heightDp: Int) = with(app) { test.resizeWindow(widthDp, heightDp) }

    fun assertTitle(title: String) {
        test.onNode(hasText(title) and isHeading()).assertIsDisplayed()
    }

    /** The list of a part. */
    fun assertAtList(part: RubricPart) {
        assertTitle(part.name)
        assertLit(part)
    }

    /** The navigation is on every screen. */
    fun assertLit(part: RubricPart) {
        tabNode("Rubrics & Classes").assertIsDisplayed().assertIsSelected()
        RubricPart.entries.forEach { if (it == part) tabNode(it.name).assertIsSelected() else tabNode(it.name).assertIsNotSelected() }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun NavTestApp.walk(
    widthDp: Int = 400,
    heightDp: Int = 900,
    fontScale: Float = 1f,
    steps: PathSteps.(ComposeUiTest) -> Unit,
) = run(widthDp, heightDp, fontScale) { PathSteps(this@walk, this).steps(this) }
