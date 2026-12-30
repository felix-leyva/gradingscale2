package de.felixlf.gradingscale2.scaffold

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBarExtras

/**
 * The corner of a window holds exactly one button: the account, or the settings in a build without accounts, whose account
 * windows lead to the settings instead. With a rail it stands at the bottom of it, without one in the titles of the lists.
 */
internal fun railFooter(layout: NavigationLayout, account: AccountSlots?, onOpenSettings: () -> Unit): @Composable () -> Unit =
    if (account != null) {
        { account.railItem(layout.showsRailLabels) }
    } else {
        { SettingsRailItem(showLabel = layout.showsRailLabels, onClick = onOpenSettings) }
    }

/** The other half of [railFooter]. The notice stands in the titles of every window. */
@Composable
internal fun rememberListTopBarExtras(
    account: AccountSlots?,
    layout: NavigationLayout,
    onOpenSettings: () -> Unit,
): ListTopBarExtras {
    val hasRail = layout.railWidth != null
    return remember(account, hasRail, onOpenSettings) {
        val button: @Composable () -> Unit = if (account != null) account.button else { { SettingsButton(onOpenSettings) } }
        ListTopBarExtras(trailing = button.takeUnless { hasRail }, notice = account?.expiredNotice)
    }
}

/** For the screens without such a title (calculators, Grades List). With a rail its button is enough, and a second one is not wanted. */
internal fun settingsOfScreens(layout: NavigationLayout, onOpenSettings: () -> Unit): (() -> Unit)? =
    onOpenSettings.takeIf { layout.railWidth == null }
