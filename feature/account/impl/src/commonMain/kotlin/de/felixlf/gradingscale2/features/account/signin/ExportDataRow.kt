package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

/** The same as [ExportDataLink] in the list of what an account holds. Nothing where the app offers no export. */
@Composable
internal fun ExportDataRow(enabled: Boolean) {
    val openExport = LocalExportDataAction.current ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = openExport)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.TableChart, contentDescription = null)
        Text(
            text = stringResource(Res.string.data_export_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExportDataRowPreview() = AppTheme(darkTheme = false) {
    CompositionLocalProvider(LocalExportDataAction provides {}) { Surface { ExportDataRow(enabled = true) } }
}
