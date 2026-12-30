package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_another_device
import de.felixlf.gradingscale2.core.ui.resources.account_panel_browser
import de.felixlf.gradingscale2.core.ui.resources.account_panel_computer
import de.felixlf.gradingscale2.core.ui.resources.account_panel_device_named
import de.felixlf.gradingscale2.core.ui.resources.account_panel_phone
import de.felixlf.gradingscale2.core.ui.resources.account_panel_tablet
import de.felixlf.gradingscale2.core.ui.resources.account_panel_this_browser
import de.felixlf.gradingscale2.core.ui.resources.account_panel_this_computer
import de.felixlf.gradingscale2.core.ui.resources.account_panel_this_device
import de.felixlf.gradingscale2.core.ui.resources.account_panel_this_phone
import de.felixlf.gradingscale2.core.ui.resources.account_panel_this_tablet
import de.felixlf.gradingscale2.entities.features.account.panel.PanelDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import org.jetbrains.compose.resources.stringResource

/**
 * "This phone · Pixel 8" for this device. Another one goes by its name, and by its kind without one. A browser's name says
 * only which browser it is, so "Web" stands before it.
 */
@Composable
internal fun deviceTitle(device: PanelDevice): String {
    val kind = stringResource(
        when (device.kind) {
            DeviceKind.Phone -> if (device.isOwn) Res.string.account_panel_this_phone else Res.string.account_panel_phone
            DeviceKind.Tablet -> if (device.isOwn) Res.string.account_panel_this_tablet else Res.string.account_panel_tablet
            DeviceKind.Computer -> if (device.isOwn) Res.string.account_panel_this_computer else Res.string.account_panel_computer
            DeviceKind.Browser -> if (device.isOwn) Res.string.account_panel_this_browser else Res.string.account_panel_browser
            null -> if (device.isOwn) Res.string.account_panel_this_device else Res.string.account_panel_another_device
        },
    )
    val name = device.name ?: return kind
    if (!device.isOwn && device.kind != DeviceKind.Browser) return name
    return stringResource(Res.string.account_panel_device_named, kind, name)
}
