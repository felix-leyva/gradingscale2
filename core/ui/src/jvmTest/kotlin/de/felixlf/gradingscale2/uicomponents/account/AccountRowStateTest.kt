package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AccountRowStateTest {
    @Test
    fun everyStateHasItsWords_andNothingIsSaidWhereNothingIsKnown() = runComposeUiTest {
        val shown = mutableMapOf<AccountIndicator, String?>()
        setContent { AccountIndicator.entries.forEach { shown[it] = accountRowState(it) } }
        waitForIdle()

        assertEquals(
            mapOf(
                AccountIndicator.Unknown to null,
                AccountIndicator.SignedOut to "Not signed in",
                AccountIndicator.SignedIn to null,
                AccountIndicator.Synced to "Synced",
                AccountIndicator.Syncing to "Syncing",
                AccountIndicator.Offline to "Offline",
                AccountIndicator.Paused to "Paused",
                AccountIndicator.ToLookAt to "To check",
                AccountIndicator.UpdateNeeded to "Update the app",
                AccountIndicator.EmailNotConfirmed to "Confirm your email",
                AccountIndicator.Expired to "Sign-in expired",
                AccountIndicator.DeletionOpen to "Deletion not finished",
            ),
            shown.toMap(),
        )
    }
}
