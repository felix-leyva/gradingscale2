package de.felixlf.gradingscale2.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.feature.export.api.ExportWindowEntry
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.koin.compose.koinInject

/**
 * Hosts "Export my data" above the navigation, so that it survives a change of tab or window size, and after the process
 * ended it is open again, on a fresh form. The entry is asked for only while the window is open. Not behind the release
 * switch: an export needs no account.
 */
@Composable
internal fun ExportHost(content: @Composable (openExport: () -> Unit) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    // One instance: whoever keeps it (the title bars) would otherwise be drawn again.
    val openExport = remember { { isOpen = true } }

    ExportSaverHost()
    CompositionLocalProvider(LocalExportDataAction provides openExport) { content(openExport) }
    if (isOpen) OpenWindow(onDismiss = { isOpen = false })
}

@Composable
private fun OpenWindow(onDismiss: () -> Unit) {
    val window = koinInject<ExportWindowEntry>()
    window(onDismiss)
}
