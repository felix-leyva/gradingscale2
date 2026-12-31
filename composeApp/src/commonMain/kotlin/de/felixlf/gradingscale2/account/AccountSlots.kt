package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.uicomponents.adaptive.ListNotice

/** What the app shows of accounts. Exists only while the release switch is on, so forgetting to ask it shows nothing. */
@Immutable
internal class AccountSlots(
    /** On every gear: something about the account waits for the teacher. Otherwise it draws nothing. */
    val settingsMark: @Composable () -> Unit,
    /** The way to the account, inside the settings, which it closes. */
    val settingsRow: @Composable () -> Unit,
    /**
     * The one card of the lists: a deletion which is not finished, an expired sign-in or a too old app. Otherwise it draws
     * nothing, not even the space of its modifier.
     */
    val expiredNotice: @Composable (modifier: Modifier) -> Unit,
    /** The cards of a new device, around the body of a list. */
    val listNotice: ListNotice,
)
