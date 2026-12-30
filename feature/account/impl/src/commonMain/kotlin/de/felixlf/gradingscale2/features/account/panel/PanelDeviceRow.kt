package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tablet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_now
import de.felixlf.gradingscale2.entities.features.account.panel.PanelDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.features.account.common.agoText
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.days

/** Read as one line. The time wraps below a name too long to share it with. */
@Composable
internal fun PanelDeviceRow(device: PanelDevice) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(device.kind.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = deviceTitle(device), style = MaterialTheme.typography.bodyLarge)
            val now = stringResource(Res.string.account_panel_now)
            Text(
                text = device.seenAgo?.let { agoText(it, soon = now) } ?: now,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun DeviceKind?.icon(): ImageVector = when (this) {
    DeviceKind.Phone -> Icons.Outlined.Smartphone
    DeviceKind.Tablet -> Icons.Outlined.Tablet
    DeviceKind.Computer -> Icons.Outlined.Laptop
    DeviceKind.Browser -> Icons.Outlined.Language
    null -> Icons.Outlined.DevicesOther
}

@Preview(widthDp = 390)
@Composable
private fun PanelDeviceRowPreview() = AppTheme(darkTheme = false) {
    Surface { PanelDeviceRow(PanelDevice(isOwn = true, kind = DeviceKind.Phone, name = "Pixel 8", seenAgo = null)) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelDeviceRowDarkPreview() = AppTheme(darkTheme = true) {
    Surface { PanelDeviceRow(PanelDevice(isOwn = false, kind = null, name = null, seenAgo = 3.days)) }
}
