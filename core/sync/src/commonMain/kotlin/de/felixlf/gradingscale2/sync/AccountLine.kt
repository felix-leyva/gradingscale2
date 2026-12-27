package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlinx.coroutines.flow.Flow

/** What a worker needs for one account and device, both over the same transport. */
internal class AccountLine(val round: SyncRound, val doorbell: Flow<DoorbellSignal>)
