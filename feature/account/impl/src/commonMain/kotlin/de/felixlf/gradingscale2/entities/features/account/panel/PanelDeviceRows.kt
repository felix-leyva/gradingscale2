package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.time.Instant

/** This device has its line also before its entry is known. */
internal fun panelDevicesOf(devices: AccountDeviceList, now: Instant): ImmutableList<PanelDevice> {
    val own = PanelDevice(isOwn = true, kind = devices.own?.kind, name = devices.own?.nameOrNull(), seenAgo = null)
    val others = devices.others.map {
        PanelDevice(isOwn = false, kind = it.kind, name = it.nameOrNull(), seenAgo = now - Instant.fromEpochMilliseconds(it.lastSeen))
    }
    return (listOf(own) + others).toImmutableList()
}

private fun AccountDevice.nameOrNull(): String? = name?.takeIf(String::isNotBlank)
