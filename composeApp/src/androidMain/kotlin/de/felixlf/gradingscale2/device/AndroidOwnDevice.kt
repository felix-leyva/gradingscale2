package de.felixlf.gradingscale2.device

import android.content.Context
import android.os.Build
import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice

/** See [DeviceNaming] for what may be read here: not `Settings.Global.DEVICE_NAME`. */
internal class AndroidOwnDevice(private val context: Context) : OwnDevice {
    override fun describe(): DeviceDescription =
        DeviceNaming.android(Build.MANUFACTURER, Build.MODEL, context.resources.configuration.smallestScreenWidthDp)
}
