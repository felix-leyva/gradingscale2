package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeAccountDevices : AccountDevices {
    val list = MutableStateFlow(AccountDeviceList.Empty)

    override fun observe() = list
}
