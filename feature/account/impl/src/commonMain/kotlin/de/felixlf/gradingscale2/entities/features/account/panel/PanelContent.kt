package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange

/** [changes] is null when the list cannot be read. */
internal data class PanelContent(val changes: List<SyncChange>?, val devices: AccountDeviceList)
