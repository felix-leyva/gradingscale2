package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class SettingsGearTest {
    private var taps = 0

    /** Null: a build without accounts. */
    private var indicator by mutableStateOf<AccountIndicator?>(null)

    private fun ComposeUiTest.show() = setContent {
        val mark = indicator?.let { shown -> @Composable { AccountWarningMark(shown) } }
        CompositionLocalProvider(LocalSettingsMark provides mark) {
            AppTheme { SettingsButton(onClick = { taps++ }) }
        }
    }

    private fun ComposeUiTest.spokenState(): String? =
        onNode(hasClickAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    @Test
    fun theButtonKeepsItsName_andSaysOnlyWhatWaitsForTheTeacher() = runComposeUiTest {
        val warnings = mapOf(
            AccountIndicator.ToLookAt to "Account, something to look at",
            AccountIndicator.UpdateNeeded to "Account, update the app",
            AccountIndicator.EmailNotConfirmed to "Account, confirm your email",
            AccountIndicator.Expired to "Account, sign-in expired",
            AccountIndicator.DeletionOpen to "Account, deletion not finished",
        )
        show()
        AccountIndicator.entries.forEach { shown ->
            indicator = shown
            waitForIdle()

            onNode(hasClickAction()).assertContentDescriptionEquals("Settings")
            assertEquals(warnings[shown], spokenState(), "$shown")
        }
    }

    @Test
    fun theMarkTakesNoRoom_andNoTaps() = runComposeUiTest {
        show()
        val bare = onNode(hasClickAction()).getUnclippedBoundsInRoot()
        assertNull(spokenState())

        indicator = AccountIndicator.Expired
        waitForIdle()

        assertEquals(bare, onNode(hasClickAction()).getUnclippedBoundsInRoot())
        onNode(hasClickAction()).performClick()
        assertEquals(1, taps)
    }
}
