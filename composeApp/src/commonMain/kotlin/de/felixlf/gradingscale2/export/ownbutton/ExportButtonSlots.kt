package de.felixlf.gradingscale2.export.ownbutton

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.account.AccountSlots

/**
 * The way to "Export my data" in a build without accounts: it stands where the account button will be. To drop it, delete
 * this package and its one use in `AppShell`.
 */
@Composable
internal fun rememberExportButtonSlots(openExport: () -> Unit): AccountSlots = remember(openExport) {
    AccountSlots(
        button = { ExportTitleButton(onClick = openExport) },
        railItem = { showLabel -> ExportRailItem(showLabel = showLabel, onClick = openExport) },
        expiredNotice = {},
    )
}
