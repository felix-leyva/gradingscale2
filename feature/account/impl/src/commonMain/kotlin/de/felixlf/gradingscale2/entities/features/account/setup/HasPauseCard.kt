package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.features.account.status.PauseCard
import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The setup stays at [de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState.SettingUp] while the engine is paused.
 * Where a [PauseCard] says why nothing moves, the first sync must not claim progress next to it. The other pauses have no
 * card, so the first sync stays on screen.
 */
internal fun SyncService.hasPauseCard(): Flow<Boolean> = status.map { PauseCard.of(it.phase) != null }.distinctUntilChanged()
