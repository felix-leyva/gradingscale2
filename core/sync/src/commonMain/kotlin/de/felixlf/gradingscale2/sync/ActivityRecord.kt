package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.SyncPause
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Clock

/**
 * The [SyncActivity] of the account that syncs. The time of one account is never shown for another; an expired sign-in keeps it,
 * because the account is still the one of this data.
 */
internal class ActivityRecord(private val clock: Clock) {
    private val mutableActivity = MutableStateFlow(SyncActivity(isRunning = false, lastSynced = null))
    val activity: StateFlow<SyncActivity> = mutableActivity.asStateFlow()

    private var accountOfTime: String? = null

    /** No worker runs any more for what was before, so nothing is running until the next one says so. */
    fun onPermit(permit: SyncPermit) {
        val isForgotten = when (permit) {
            SyncPermit.Off -> true
            is SyncPermit.Blocked -> permit.reason == SyncPause.OTHER_ACCOUNT
            is SyncPermit.Run -> permit.uid != accountOfTime
        }
        if (permit is SyncPermit.Run) accountOfTime = permit.uid
        mutableActivity.update { SyncActivity(isRunning = false, lastSynced = it.lastSynced.takeUnless { isForgotten }) }
    }

    fun onRunning(isRunning: Boolean) = mutableActivity.update { it.copy(isRunning = isRunning) }

    fun onRoundDone() = mutableActivity.update { it.copy(lastSynced = clock.now()) }
}
