package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The setup stays at [de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState.SettingUp] while the engine is paused and
 * moves nothing. Nothing may claim progress then: the account notices say what is wrong.
 */
internal fun SyncService.isPaused(): Flow<Boolean> = status.map { it.phase is SyncPhase.Paused }.distinctUntilChanged()
