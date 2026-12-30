package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_devices
import de.felixlf.gradingscale2.entities.features.account.panel.PanelDevice
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PanelDevices(devices: ImmutableList<PanelDevice>) {
    Column {
        Text(
            text = stringResource(Res.string.account_panel_devices).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        devices.forEach { PanelDeviceRow(it) }
    }
}

@Preview(widthDp = 390)
@Composable
private fun PanelDevicesPreview() = AppTheme(darkTheme = false) {
    Surface { PanelDevices(previewPanelDevices()) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelDevicesDarkPreview() = AppTheme(darkTheme = true) {
    Surface { PanelDevices(previewPanelDevices()) }
}
