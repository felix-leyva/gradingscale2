package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.feature.account.api.AccountSettingsRowEntry
import de.felixlf.gradingscale2.feature.account.api.AccountWarningMarkEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.uicomponents.adaptive.ListNotice
import de.felixlf.gradingscale2.uicomponents.adaptive.LocalWindowTakeover
import org.koin.compose.koinInject
import kotlin.time.Duration

/**
 * The only place that asks [AccountFeatures] about account screens. Off: [content] gets null and no entry is asked for,
 * because drawing one creates the AccountService. On: it also hosts the account windows, above the navigation, so that a
 * running call survives a change of tab or window size. [leaveScreens] (before the data is removed) and
 * [closeScreens] (before the first sync) return when no screen can write any more.
 * [onOpenRubric] and [onOpenClass] lead from "What sync changed" to a screen, after its window has closed.
 * The settings lead to the account and stay until the window that replaces them is on screen ([onCloseSettings]).
 * While [isSettingsOpen], no window opens by itself over them.
 */
@Composable
internal fun AccountHost(
    leaveScreens: suspend () -> Unit,
    closeScreens: suspend () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onOpenClass: (classId: String) -> Unit,
    onCloseSettings: () -> Unit,
    isSettingsOpen: Boolean,
    content: @Composable (AccountSlots?) -> Unit,
) {
    if (koinInject<AccountFeatures>().isEnabled) {
        AccountHostSwitchedOn(
            leaveScreens,
            closeScreens,
            onOpenRubric,
            onOpenClass,
            onCloseSettings,
            isSettingsOpen,
            content,
        )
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
    onCloseSettings: () -> Unit,
    isSettingsOpen: Boolean,
    content: @Composable (AccountSlots?) -> Unit,
) {
    val firstSyncWindow = koinInject<FirstSyncWindowEntry>()
    val resumeDeletion = koinInject<ResumeDeletionUseCase>()
    val handOverShares = koinInject<HandOverSharesUseCase>()
    val announceSignIn = koinInject<SignInAnnouncementEntry>()
    val getUnfinishedDeletion = koinInject<GetUnfinishedDeletionUseCase>()
    val watchDeletedElsewhere = koinInject<WatchAccountDeletedElsewhereUseCase>()
    var openWindow by rememberSaveable { mutableStateOf<AccountWindow?>(null) }
    var isFirstSyncShowing by remember { mutableStateOf(false) }
    // The settings stay open until the window that replaces them is on screen, or the screen behind flashes (#472).
    var isReplacingSettings by rememberSaveable { mutableStateOf(false) }
    val currentCloseSettings by rememberUpdatedState(onCloseSettings)
    val closeReplacedSettings = {
        if (isReplacingSettings) {
            isReplacingSettings = false
            currentCloseSettings()
        }
    }
    // The account was deleted on another device and nobody has been asked about the data here yet.
    var isQuestionWaiting by rememberSaveable { mutableStateOf(false) }
    val show = { window: AccountWindow? ->
        if (window == AccountWindow.DeleteAccount) isQuestionWaiting = false
        openWindow = window
    }
    // A window that was closed during a call is still the open one: replacing it would cut the call off.
    val open = { window: AccountWindow -> if (openWindow == null) show(window) }
    LaunchedEffect(resumeDeletion) { resumeDeletion() }
    // Never ends: it waits for the sign-in and for the answer about the data on this device.
    LaunchedEffect(handOverShares) { handOverShares() }
    // Never ends either: it says once after each sign-in that this device is in sync.
    LaunchedEffect(announceSignIn) { announceSignIn() }
    // Never ends either. A question from an earlier start does not open by itself again: the mark on the gear and the notice lead to it.
    LaunchedEffect(watchDeletedElsewhere) { watchDeletedElsewhere().collect { isQuestionWaiting = true } }
    LaunchedEffect(isQuestionWaiting, openWindow, isFirstSyncShowing, isSettingsOpen) {
        if (!isQuestionWaiting || openWindow != null || isFirstSyncShowing || isSettingsOpen) return@LaunchedEffect
        // While another window was open the question can have been answered there, or taken back by a sign-in.
        val isStillOpen = getUnfinishedDeletion.isDeletedElsewhere()
        // Reading takes a moment, in which a window can have opened: then this runs again once it has closed.
        if (openWindow != null || isFirstSyncShowing) return@LaunchedEffect
        if (isStillOpen) show(AccountWindow.DeleteAccount) else isQuestionWaiting = false
    }

    // No window will say so: it ended before it drew anything, or the teacher closed the settings meanwhile.
    LaunchedEffect(isReplacingSettings, openWindow, isSettingsOpen) {
        if (openWindow == null || !isSettingsOpen) closeReplacedSettings()
    }

    content(
        rememberAccountSlots(
            // The window is open before the settings close: in between, one that waits for that would open.
            onAccount = {
                when {
                    openWindow == null -> {
                        isReplacingSettings = true
                        show(AccountWindow.Account)
                    }
                    // A second tap while the window is on its way changes nothing.
                    !isReplacingSettings -> onCloseSettings()
                }
            },
            onSignIn = { open(AccountWindow.SignIn) },
            onFinishDeletion = { open(AccountWindow.DeleteAccount) },
        ),
    )

    CompositionLocalProvider(LocalWindowTakeover provides closeReplacedSettings.takeIf { isReplacingSettings }) {
        AccountWindows(openWindow, show, leaveScreens, onOpenRubric, onOpenClass)
    }
    // Composed all the time, so that it knows what happened since the sign-in; it draws only while no other window is open.
    firstSyncWindow(
        isAllowed = openWindow == null && !isSettingsOpen,
        isAccountWindowOpen = openWindow != null,
        leaveScreens = closeScreens,
        onShowingChange = { isFirstSyncShowing = it },
    )
}

/** Without patience for the server: this question is only in the record on this device. */
private suspend fun GetUnfinishedDeletionUseCase.isDeletedElsewhere(): Boolean =
    (invoke(Duration.ZERO) as? UnfinishedDeletion.LocalData)?.isDeletedElsewhere == true

/**
 * Kept, with the first callbacks: new slots would draw every title bar again. The row in the settings opens the panel, which
 * hands on to the sign-in window where that belongs; "Sign in again" goes there directly.
 */
@Composable
private fun rememberAccountSlots(onAccount: () -> Unit, onSignIn: () -> Unit, onFinishDeletion: () -> Unit): AccountSlots {
    val warningMark = koinInject<AccountWarningMarkEntry>()
    val settingsRow = koinInject<AccountSettingsRowEntry>()
    val expiredNotice = koinInject<SignInExpiredNoticeEntry>()
    val onUpdate = rememberOpenAppUpdate()
    val firstSyncNotice = koinInject<FirstSyncNoticeEntry>()
    return remember(warningMark, settingsRow, expiredNotice, onUpdate, firstSyncNotice) {
        AccountSlots(
            settingsMark = { warningMark() },
            settingsRow = { settingsRow(onClick = onAccount) },
            expiredNotice = { modifier ->
                expiredNotice(
                    modifier = modifier,
                    onSignInAgain = onSignIn,
                    onFinishDeletion = onFinishDeletion,
                    onUpdate = onUpdate,
                )
            },
            listNotice = ListNotice { isListEmpty, body ->
                firstSyncNotice(Modifier, isListEmpty, onSignIn, body)
            },
        )
    }
}
