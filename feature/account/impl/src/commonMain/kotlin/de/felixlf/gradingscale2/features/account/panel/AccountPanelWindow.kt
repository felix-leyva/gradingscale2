package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIEvent
import de.felixlf.gradingscale2.features.account.common.rememberWindowDismissal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppModalBottomSheet
import de.felixlf.gradingscale2.uicomponents.adaptive.SidePanel
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import org.jetbrains.compose.resources.stringResource

/**
 * The account sheet, or beside the navigation rail of [railWidth] a panel. It draws nothing until its model knows that it
 * is the right window, and ends with exactly one of [onDismiss] and the [links].
 */
@Composable
internal fun AccountPanelWindow(
    railWidth: Dp?,
    onDismiss: () -> Unit,
    links: PanelLinks,
    viewModel: AccountPanelViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentLinks by rememberUpdatedState(links)
    val dismissal = rememberWindowDismissal(callState = viewModel.uiState, onCancelBrowser = {}, onDismiss = onDismiss)
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        // No window opens for a teacher who closed this one.
        if (dismissal.isRequested) return@ObserveAsEvents dismissal.answer()
        when (event) {
            AccountPanelUIEvent.OpenSignIn -> dismissal.answer { currentLinks.onSignInAgain() }
            AccountPanelUIEvent.Finished -> dismissal.answer()
        }
    }
    if (dismissal.isRequested || uiState.account == null) return
    val once = PanelLinks(
        onSignInAgain = { dismissal.answer { currentLinks.onSignInAgain() } },
        onDeleteAccount = { dismissal.answer { currentLinks.onDeleteAccount() } },
        onShowSyncChanges = { dismissal.answer { currentLinks.onShowSyncChanges() } },
        onSignInMethods = { dismissal.answer { currentLinks.onSignInMethods() } },
        onMySharedItems = links.onMySharedItems?.let { { dismissal.answer { currentLinks.onMySharedItems?.invoke() } } },
        onUpdate = links.onUpdate?.let { { currentLinks.onUpdate?.invoke() } },
    )
    val content = @Composable { contentPadding: PaddingValues ->
        AccountPanelContent(uiState, contentPadding, once, isWide = railWidth != null, onCommand = viewModel::sendCommand)
    }
    if (railWidth == null) {
        AppModalBottomSheet(onDismissRequest = dismissal::request) {
            content(PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp))
        }
    } else {
        SidePanel(onDismissRequest = dismissal::request, railWidth = railWidth, title = stringResource(Res.string.account_label)) {
            content(PaddingValues(20.dp))
        }
    }
}
