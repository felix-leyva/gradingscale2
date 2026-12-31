package de.felixlf.gradingscale2.account

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** The button of the settings: a labelled one has its name as text, the others say it. */
internal val settingsGear = hasClickAction() and (hasText("Settings") or hasContentDescription("Settings"))

/** The way of the teacher to the real account screens: gear, then the row of the settings. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openAccount() {
    openSettings()
    onNodeWithText("Account and sync").performScrollTo().performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openSettings() {
    onNode(settingsGear).performClick()
    waitForIdle()
}
