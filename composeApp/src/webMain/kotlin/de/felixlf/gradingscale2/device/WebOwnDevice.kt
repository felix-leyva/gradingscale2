package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import kotlin.js.ExperimentalWasmJsInterop

/** See [DeviceNaming] for what may be read here. */
internal class WebOwnDevice : OwnDevice {
    override fun describe(): DeviceDescription = DeviceNaming.browser(userAgent())
}

@OptIn(ExperimentalWasmJsInterop::class)
private fun userAgent(): String = js("navigator.userAgent")
