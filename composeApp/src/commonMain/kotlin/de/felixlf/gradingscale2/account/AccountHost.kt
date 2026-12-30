package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import de.felixlf.gradingscale2.scaffold.currentNavigationLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListNotice
import org.koin.compose.koinInject

/**
 * The only place that asks [AccountFeatures] about account screens. Off: [content] gets null and no entry is asked for,
 * because drawing one creates the AccountService. On: it also hosts the account windows, above the navigation, so that a
 * running call survives a change of tab or window size. [leaveScreens] (before the data is removed) and
 * [closeScreens] (before the first sync) return when no screen can write any more.
 * [onOpenRubric] and [onOpenClass] lead from "What sync changed" to a screen, after its window has closed.
 */
@Composable
internal fun AccountHost(
    leaveScreens: suspend () -> Unit,
    closeScreens: suspend () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onOpenClass: (classId: String) -> Unit,
    content: @Composable (AccountSlots?) -> Unit,
) {
    if (koinInject<AccountFeatures>().isEnabled) {
        AccountHostSwitchedOn(leaveScreens, closeScreens, onOpenRubric, onOpenClass, content)
    } else {
        content(null)
    }
}

@Composable
private fun AccountHostSwitchedOn(
    leaveScreens: suspend () -> Unit,
    closeScreens: suspend () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onOpenClass: (classId: String) -> Unit,
    content: @Composable (AccountSlots?) -> Unit,
) {
    val signInWindow = koinInject<SignInWindowEntry>()
    val deleteAccountWindow = koinInject<DeleteAccountWindowEntry>()
    val firstSyncWindow = koinInject<FirstSyncWindowEntry>()
    val resumeDeletion = koinInject<ResumeDeletionUseCase>()
    val handOverShares = koinInject<HandOverSharesUseCase>()
    val announceSignIn = koinInject<SignInAnnouncementEntry>()
    var openWindow by rememberSaveable { mutableStateOf<AccountWindow?>(null) }
    // A window that was closed during a call is still the open one: replacing it would cut the call off.
    val open = { window: AccountWindow -> openWindow = openWindow ?: window }
    LaunchedEffect(resumeDeletion) { resumeDeletion() }
    // Never ends: it waits for the sign-in and for the answer about the data on this device.
    LaunchedEffect(handOverShares) { handOverShares() }
    // Never ends either: it says once after each sign-in that this device is in sync.
    LaunchedEffect(announceSignIn) { announceSignIn() }

    content(rememberAccountSlots(onOpen = { open(AccountWindow.SignIn) }, onFinishDeletion = { open(AccountWindow.DeleteAccount) }))

    when (openWindow) {
        AccountWindow.SignIn ->
            signInWindow(
                onDismiss = { openWindow = null },
                onDeleteAccount = { openWindow = AccountWindow.DeleteAccount },
                onShowSyncChanges = { openWindow = AccountWindow.SyncChanges },
            )
        AccountWindow.DeleteAccount ->
            deleteAccountWindow(
                onDismiss = { openWindow = null },
                onSignIn = { openWindow = AccountWindow.SignIn },
                leaveScreens = leaveScreens,
            )
        AccountWindow.SyncChanges -> SyncChangesWindow(
            onDismiss = { openWindow = null },
            onOpenRubric = { rubricId ->
                openWindow = null
                onOpenRubric(rubricId)
            },
            onOpenClass = { classId ->
                openWindow = null
                onOpenClass(classId)
            },
        )
        null -> Unit
    }
    // Composed all the time, so that it knows what happened since the sign-in; it draws only while no other window is open.
    firstSyncWindow(isAllowed = openWindow == null, leaveScreens = closeScreens)
}

/** Its entry is asked for only now, so nothing reads the list before the teacher opens it. */
@Composable
private fun SyncChangesWindow(onDismiss: () -> Unit, onOpenRubric: (String) -> Unit, onOpenClass: (String) -> Unit) {
    val entry = koinInject<SyncChangesWindowEntry>()
    entry(currentNavigationLayout().railWidth, onDismiss, onOpenRubric, onOpenClass)
}

/** Kept, with the first callbacks: new slots would draw every title bar again. */
@Composable
private fun rememberAccountSlots(onOpen: () -> Unit, onFinishDeletion: () -> Unit): AccountSlots {
    val button = koinInject<AccountButtonEntry>()
    val railItem = koinInject<AccountRailItemEntry>()
    val expiredNotice = koinInject<SignInExpiredNoticeEntry>()
    val onUpdate = rememberOpenAppUpdate()
    val firstSyncNotice = koinInject<FirstSyncNoticeEntry>()
    return remember(button, railItem, expiredNotice, onUpdate, firstSyncNotice) {
        AccountSlots(
            button = { button(modifier = Modifier, onClick = onOpen) },
            railItem = { showLabel -> railItem(modifier = Modifier, showLabel = showLabel, onClick = onOpen) },
            expiredNotice = { modifier ->
                expiredNotice(
                    modifier = modifier,
                    onSignInAgain = onOpen,
                    onFinishDeletion = onFinishDeletion,
                    onUpdate = onUpdate,
                )
            },
            listNotice = ListNotice { hasNoRubric, isListEmpty, body ->
                firstSyncNotice(Modifier, hasNoRubric, isListEmpty, onOpen, body)
            },
        )
    }
}
