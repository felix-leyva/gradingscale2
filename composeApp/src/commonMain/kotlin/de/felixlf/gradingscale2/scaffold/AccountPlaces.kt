package de.felixlf.gradingscale2.scaffold

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.account.AccountSlots
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBarExtras

/** A window shows exactly one account button: at the bottom of the rail if there is one, else in the titles of the lists. */
internal fun AccountSlots.railFooter(layout: NavigationLayout): @Composable () -> Unit = { railItem(layout.showsRailLabels) }

/** The other half of [railFooter]. The notice stands in the titles of every window. */
@Composable
internal fun rememberListTopBarExtras(account: AccountSlots?, layout: NavigationLayout): ListTopBarExtras {
    val hasRail = layout.railWidth != null
    return remember(account, hasRail) {
        ListTopBarExtras(trailing = account?.button.takeUnless { hasRail }, notice = account?.expiredNotice)
    }
}
