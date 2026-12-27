package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier

/**
 * What stands at the place of the account: at the foot of the rail or in the titles of the lists. `AccountHost` makes one
 * only while the release switch is on, so forgetting to ask it shows nothing of accounts. Without them "Export my data"
 * takes the place (`export/ownbutton`).
 */
@Immutable
internal class AccountSlots(
    val button: @Composable () -> Unit,
    val railItem: @Composable (showLabel: Boolean) -> Unit,
    /** Draws nothing, not even the space of its modifier, unless the sign-in is expired. */
    val expiredNotice: @Composable (modifier: Modifier) -> Unit,
)
