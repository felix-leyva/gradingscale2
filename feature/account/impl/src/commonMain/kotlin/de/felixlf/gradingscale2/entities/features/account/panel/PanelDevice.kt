package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlin.time.Duration

/** One line of the devices. [seenAgo] is null for this device, which is always "now". */
internal data class PanelDevice(
    val isOwn: Boolean,
    val kind: DeviceKind?,
    val name: String?,
    val seenAgo: Duration?,
) {
    /** A device can be named after its owner. */
    override fun toString(): String = "PanelDevice(isOwn=$isOwn, kind=$kind, seenAgo=$seenAgo)"
}
