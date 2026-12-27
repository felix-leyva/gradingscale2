package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice

/** See [DeviceNaming] for what may be read here: neither the host nor the user. */
internal class DesktopOwnDevice : OwnDevice {
    override fun describe(): DeviceDescription = DeviceNaming.desktop(System.getProperty("os.name"))
}
