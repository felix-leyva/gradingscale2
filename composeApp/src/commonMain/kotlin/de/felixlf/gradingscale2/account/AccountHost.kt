package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.koin.compose.koinInject

/**
 * The only place that asks [AccountFeatures] about account screens. Off: [content] gets null and no entry is asked for,
 * because drawing one creates the AccountService. On: it also hosts the sign-in window, above the navigation, so that a
 * running call survives a change of tab or window size.
 */
@Composable
internal fun AccountHost(content: @Composable (AccountSlots?) -> Unit) {
    if (koinInject<AccountFeatures>().isEnabled) AccountHostSwitchedOn(content) else content(null)
}

@Composable
private fun AccountHostSwitchedOn(content: @Composable (AccountSlots?) -> Unit) {
    val signInWindow = koinInject<SignInWindowEntry>()
    var isWindowOpen by rememberSaveable { mutableStateOf(false) }

    content(rememberAccountSlots(onOpen = { isWindowOpen = true }))
    if (isWindowOpen) {
        ExportClosesThisWindowFirst(close = { isWindowOpen = false }) { signInWindow(onDismiss = { isWindowOpen = false }) }
    }
}

/** One window at a time. Closing at once is safe, because the window offers no export while a call runs. */
@Composable
private fun ExportClosesThisWindowFirst(close: () -> Unit, window: @Composable () -> Unit) {
    val openExport = LocalExportDataAction.current
    val closeAndOpenExport = openExport?.let {
        {
            close()
            it()
        }
    }
    CompositionLocalProvider(LocalExportDataAction provides closeAndOpenExport, content = window)
}

/** Kept, with the first [onOpen]: new slots would draw every title bar again. */
@Composable
private fun rememberAccountSlots(onOpen: () -> Unit): AccountSlots {
    val button = koinInject<AccountButtonEntry>()
    val railItem = koinInject<AccountRailItemEntry>()
    val expiredNotice = koinInject<SignInExpiredNoticeEntry>()
    return remember(button, railItem, expiredNotice) {
        AccountSlots(
            button = { button(modifier = Modifier, onClick = onOpen) },
            railItem = { showLabel -> railItem(modifier = Modifier, showLabel = showLabel, onClick = onOpen) },
            expiredNotice = { modifier -> expiredNotice(modifier = modifier, onSignInAgain = onOpen) },
        )
    }
}
