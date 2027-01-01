package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_title
import de.felixlf.gradingscale2.core.ui.resources.account_student_terms
import de.felixlf.gradingscale2.core.ui.resources.mine_title
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_title
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIState
import de.felixlf.gradingscale2.features.account.common.rememberOpenStudentDataTerms
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import org.jetbrains.compose.resources.stringResource

/** The ways on. "What sync changed" has a row of its own only while no card leads there. */
@Composable
internal fun PanelRows(uiState: AccountPanelUIState, links: PanelLinks = PanelLinks()) {
    Column {
        links.onMySharedItems?.let {
            WindowLinkRow(Icons.Outlined.IosShare, stringResource(Res.string.mine_title), sharedValue(uiState), onClick = it)
        }
        if (!uiState.isExpired) {
            val names = uiState.signInMethods.map { providerName(it) }.joinToString().takeIf(String::isNotEmpty)
            WindowLinkRow(Icons.Outlined.Key, stringResource(Res.string.account_methods_title), names, onClick = links.onSignInMethods)
        }
        WindowLinkRow(
            icon = Icons.Outlined.Description,
            title = stringResource(Res.string.account_student_terms),
            onClick = rememberOpenStudentDataTerms(),
        )
        if (uiState.hasSeenChangesOnly) {
            WindowLinkRow(Icons.Outlined.History, stringResource(Res.string.sync_changes_title), onClick = links.onShowSyncChanges)
        }
    }
}

/** A count of nothing says nothing. */
private fun sharedValue(uiState: AccountPanelUIState): String? = uiState.sharedCount?.takeIf { it > 0 && !uiState.isExpired }?.toString()

@Composable
private fun PanelRowsPreview(darkTheme: Boolean, uiState: AccountPanelUIState) = AppTheme(darkTheme = darkTheme) {
    Surface { PanelRows(uiState, PanelLinks(onMySharedItems = {})) }
}

@Preview(widthDp = 390)
@Composable
private fun PanelRowsLightPreview() = PanelRowsPreview(darkTheme = false, previewPanel())

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelRowsExpiredDarkPreview() = PanelRowsPreview(darkTheme = true, previewPanelExpired())
