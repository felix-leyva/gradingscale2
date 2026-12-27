package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import platform.UIKit.UIDevice

/** See [DeviceNaming] for what may be read here: not `UIDevice.name`. */
internal class IosOwnDevice : OwnDevice {
    override fun describe(): DeviceDescription = DeviceNaming.apple(UIDevice.currentDevice.model)
}
