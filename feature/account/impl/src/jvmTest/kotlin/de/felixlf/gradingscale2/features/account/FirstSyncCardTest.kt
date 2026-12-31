package de.felixlf.gradingscale2.features.account

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNotice
import de.felixlf.gradingscale2.features.account.setup.FirstSyncCardContent
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whether the list is empty is all that the screen says; the notice knows about the rest of the device. */
@OptIn(ExperimentalTestApi::class)
class FirstSyncCardTest {
    private var signIns = 0

    private fun ComposeUiTest.show(notice: FirstSyncNotice, isListEmpty: Boolean) {
        setContent {
            AppTheme { FirstSyncCardContent(Modifier, notice, isListEmpty, onSignIn = { signIns++ }) { Text("The list") } }
        }
        waitForIdle()
    }

    @Test
    fun `the offer stands above an empty list and leads to the sign-in`() = runComposeUiTest {
        show(FirstSyncNotice.SignInOffer, isListEmpty = true)

        onNodeWithText("Already use GradingScale on another device?").assertIsDisplayed()
        onNodeWithText("The list").assertIsDisplayed()
        onNodeWithText("Sign in").performClick()
        assertEquals(1, signIns)
    }

    @Test
    fun `a list with something in it has no offer`() = runComposeUiTest {
        show(FirstSyncNotice.SignInOffer, isListEmpty = false)

        onNodeWithText("Already use GradingScale on another device?").assertDoesNotExist()
        onNodeWithText("The list").assertIsDisplayed()
    }

    @Test
    fun `without a notice there is only the list`() = runComposeUiTest {
        show(FirstSyncNotice.None, isListEmpty = true)

        onNodeWithText("Already use GradingScale on another device?").assertDoesNotExist()
        onNodeWithText("The list").assertIsDisplayed()
    }
}
