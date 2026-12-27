package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.jetbrains.compose.resources.stringResource

/** An export needs no account, so who is not signed in finds it too. Nothing where the app offers none. */
@Composable
internal fun ExportDataLink(enabled: Boolean) {
    val openExport = LocalExportDataAction.current ?: return
    LinkButton(text = stringResource(Res.string.data_export_title), enabled = enabled, onClick = openExport)
}

@Preview
@Composable
private fun ExportDataLinkPreview() = AppTheme(darkTheme = false) {
    CompositionLocalProvider(LocalExportDataAction provides {}) { Surface { ExportDataLink(enabled = true) } }
}
