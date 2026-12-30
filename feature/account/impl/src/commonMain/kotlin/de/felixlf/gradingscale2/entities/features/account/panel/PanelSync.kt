package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState

internal data class PanelSync(val status: SyncStatus, val activity: SyncActivity, val setup: SyncSetupState)
