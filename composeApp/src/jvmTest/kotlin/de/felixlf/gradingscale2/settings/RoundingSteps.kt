package de.felixlf.gradingscale2.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.navigation.PathSteps
import kotlin.test.assertEquals

/** Chooses the decimals in the settings window (#398), above the screen that is open, which stays as it is. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.chooseDecimals(option: String) {
    tap(test.onNode(hasClickAction() and (hasContentDescription("Settings") or hasText("Settings"))))
    tapText(option)
    test.onNodeWithText(option).assertIsSelected()
    back()
    settle()
}

/** Past the pause after typing, and after which a field shows a number that it was given. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.settle() {
    test.mainClock.advanceTimeBy(PAUSE_MILLIS)
    letPass(PAUSE_MILLIS)
}

/** Each is a part of any text, also of one that is only read out. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.assertTexts(shown: List<String>, notShown: List<String> = emptyList()) {
    test.waitForIdle()
    fun isShown(text: String) = test.onAllNodes(
        hasText(text, substring = true) or hasContentDescription(text, substring = true),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().isNotEmpty()
    assertEquals(emptyList(), shown.filterNot(::isShown), "not shown")
    assertEquals(emptyList(), notShown.filter(::isShown), "still shown")
}

private const val PAUSE_MILLIS = 600L
