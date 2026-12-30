package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** In a pause which stops the worker no round starts: then the button comes back after this. */
private val LONGEST_WAIT_FOR_START = 3.seconds
private val LONGEST_ROUND = 1.minutes

/** "Sync now", which also retries the first sync if it is not set up. */
internal class SyncNowRun(private val sync: SyncService, private val setup: SyncSetup) {
    /** Returns when the round that was asked for has ended, as far as that can be seen. */
    suspend operator fun invoke() {
        val state = setup.state.value
        if (state != SyncSetupState.Done && state !is SyncSetupState.SettingUp) setup.retry()
        sync.syncNow()
        withTimeoutOrNull(LONGEST_WAIT_FOR_START) { sync.activity.first { it.isRunning } } ?: return
        withTimeoutOrNull(LONGEST_ROUND) { sync.activity.first { !it.isRunning } }
    }
}
