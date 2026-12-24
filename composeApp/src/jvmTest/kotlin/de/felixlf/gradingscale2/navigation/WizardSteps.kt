package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement

internal const val WIZARD_RUBRIC = "Essay"
internal const val WIZARD_CRITERION = "Structure"
internal const val WIZARD_DESCRIPTOR = "Clear and complete"

/** From the start of the app to the first step of the wizard. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.openWizard() {
    tapTab("Rubrics & Classes")
    tapTab("Rubrics")
    tap(test.onNode(hasClickAction() and (hasText("New rubric") or hasContentDescription("New rubric"))))
}

/** Fills in what each step needs and stops at [step], 1 to 5. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.fillWizardUpTo(step: Int) {
    if (step > 1) {
        test.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(WIZARD_RUBRIC)
        tapNext()
    }
    if (step > 2) {
        tap(test.onNode(hasText("Add criterion") or hasText("Add main criterion")).performScrollTo())
        test.onNode(hasSetTextAction() and hasText("New criterion")).performScrollTo().performTextReplacement(WIZARD_CRITERION)
        test.waitForIdle()
    }
    repeat(step - 2) { tapNext() }
    assertWizardStep(step)
}

/** At step 4: the text of the best grade. On the phone in a sheet, on a wide window in the table. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.writeDescriptor(text: String = WIZARD_DESCRIPTOR) {
    val row = hasContentDescription("Edit level descriptors of $WIZARD_CRITERION", substring = true)
    val isPhone = test.onAllNodes(row).fetchSemanticsNodes().isNotEmpty()
    if (isPhone) tap(test.onNode(row))
    test.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(text)
    test.waitForIdle()
    if (isPhone) tapText("Done")
    check(test.onAllNodes(isRoot()).fetchSemanticsNodes().size == 1) { "The sheet is still open" }
}

/** The phone names the step in the title, a wide window in the list of steps. */
@OptIn(ExperimentalTestApi::class)
internal fun PathSteps.assertWizardStep(step: Int) {
    test.onNode(hasText("Step $step of 5", substring = true)).assertIsDisplayed()
}

/** "Next" on the phone, "Next: Criteria" on a wide window. */
@OptIn(ExperimentalTestApi::class)
private fun PathSteps.tapNext() = tap(test.onNode(hasText("Next", substring = true) and hasClickAction()))
