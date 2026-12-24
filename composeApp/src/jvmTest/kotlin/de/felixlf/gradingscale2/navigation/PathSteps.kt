package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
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
internal class PathSteps(private val app: NavTestApp, private val test: ComposeUiTest) {
    val state: AppNavState get() = app.controller.state

    /** The mouse leaves again: over an icon it would show a tooltip, which can lie on the next thing to tap. */
    fun tap(node: SemanticsNodeInteraction) {
        node.performClick()
        test.waitForIdle()
        test.onAllNodes(isRoot()).onFirst().performMouseInput { moveTo(Offset.Zero) }
        test.waitForIdle()
    }

    fun tapText(text: String) = tap(test.onNodeWithText(text))

    fun tapNamed(contentDescription: String) = tap(test.onNodeWithContentDescription(contentDescription))

    /** A tab of the bar or rail, with or without a visible label. */
    fun tabNode(name: String): SemanticsNodeInteraction =
        test.onNode(isSelectable() and (hasText(name) or hasContentDescription(name)) and !hasAnyAncestor(isDialog()))

    fun tapTab(name: String) = tap(tabNode(name))

    /** The system's Back. */
    fun back() = with(app) { test.navigate { back() } }

    fun assertTitle(title: String) {
        test.onNode(hasText(title) and isHeading()).assertIsDisplayed()
    }

    /** The list of a part, with both bars. */
    fun assertAtList(part: RubricPart) {
        assertTitle(part.name)
        tabNode("Rubrics & Classes").assertIsSelected()
        tabNode(part.name).assertIsSelected()
    }

    /** A deeper screen hides the bars. */
    fun assertNoBars() {
        test.onNode(isSelectable() and hasContentDescription("Grade Importer")).assertDoesNotExist()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun NavTestApp.walk(widthDp: Int = 400, heightDp: Int = 900, steps: PathSteps.(ComposeUiTest) -> Unit) =
    run(widthDp, heightDp) { PathSteps(this@walk, this).steps(this) }
