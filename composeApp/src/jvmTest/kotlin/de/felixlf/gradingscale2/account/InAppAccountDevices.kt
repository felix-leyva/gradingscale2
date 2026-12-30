package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf

/** The devices that the last sync round read; the first is this one. */
internal class InAppAccountDevices(vararg devices: AccountDevice) : AccountDevices {
    private val list = AccountDeviceList(devices.firstOrNull(), devices.drop(1).toImmutableList())

    override fun observe() = flowOf(list)
}
