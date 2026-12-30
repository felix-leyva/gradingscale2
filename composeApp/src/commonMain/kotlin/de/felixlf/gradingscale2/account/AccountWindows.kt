package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInMethodsWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.MySharedItemsWindowEntry
import de.felixlf.gradingscale2.scaffold.currentNavigationLayout
import org.koin.compose.koinInject

/**
 * The window that is [open]. Each entry is asked for only when its window opens, so that nothing is read or created before.
 * [show] replaces the window; null closes it.
 */
@Composable
internal fun AccountWindows(
    open: AccountWindow?,
    show: (AccountWindow?) -> Unit,
    leaveScreens: suspend () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onOpenClass: (classId: String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val onSettings = {
        show(null)
        onOpenSettings()
    }
    when (open) {
        AccountWindow.SignIn -> SignInWindow(show, onSettings)
        AccountWindow.Account -> AccountPanel(show, onSettings, leaveScreens)
        AccountWindow.SignInMethods -> koinInject<SignInMethodsWindowEntry>()(onDismiss = { show(null) })
        AccountWindow.MySharedItems -> koinInject<MySharedItemsWindowEntry>()(onDismiss = { show(null) })
        AccountWindow.DeleteAccount -> koinInject<DeleteAccountWindowEntry>()(
            onDismiss = { show(null) },
            onSignIn = { show(AccountWindow.SignIn) },
            leaveScreens = leaveScreens,
        )
        AccountWindow.SyncChanges -> SyncChangesWindow(
            onDismiss = { show(null) },
            onOpenRubric = { rubricId ->
                show(null)
                onOpenRubric(rubricId)
            },
            onOpenClass = { classId ->
                show(null)
                onOpenClass(classId)
            },
        )
        null -> Unit
    }
}

@Composable
private fun SignInWindow(show: (AccountWindow?) -> Unit, onSettings: () -> Unit) {
    val entry = koinInject<SignInWindowEntry>()
    entry(
        onDismiss = { show(null) },
        onDeleteAccount = { show(AccountWindow.DeleteAccount) },
        onSettings = onSettings,
        onMySharedItems = sharedItemsLink(show),
    )
}

@Composable
private fun AccountPanel(show: (AccountWindow?) -> Unit, onSettings: () -> Unit, leaveScreens: suspend () -> Unit) {
    val entry = koinInject<AccountPanelEntry>()
    entry(
        railWidth = currentNavigationLayout().railWidth,
        onDismiss = { show(null) },
        onSignInAgain = { show(AccountWindow.SignIn) },
        onDeleteAccount = { show(AccountWindow.DeleteAccount) },
        onShowSyncChanges = { show(AccountWindow.SyncChanges) },
        onSignInMethods = { show(AccountWindow.SignInMethods) },
        onSettings = onSettings,
        onMySharedItems = sharedItemsLink(show),
        onUpdate = rememberOpenAppUpdate(),
        leaveScreens = leaveScreens,
    )
}

/** Null in a build or on a platform without sharing. */
@Composable
private fun sharedItemsLink(show: (AccountWindow?) -> Unit): (() -> Unit)? =
    if (koinInject<SharingAvailability>().isAvailable) {
        { show(AccountWindow.MySharedItems) }
    } else {
        null
    }

@Composable
private fun SyncChangesWindow(onDismiss: () -> Unit, onOpenRubric: (String) -> Unit, onOpenClass: (String) -> Unit) {
    val entry = koinInject<SyncChangesWindowEntry>()
    entry(currentNavigationLayout().railWidth, onDismiss, onOpenRubric, onOpenClass)
}
