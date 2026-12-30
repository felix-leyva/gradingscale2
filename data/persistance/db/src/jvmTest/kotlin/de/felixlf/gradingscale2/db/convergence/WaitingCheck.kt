package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason

/** Whether a device still has something to send, to settle or to take over. */
internal object WaitingCheck {
    /** Not with "Try again" of a notice: that would make a change that got stuck look sent. */
    suspend fun problems(world: SyncWorld): List<ConvergenceProblem> {
        val waiting = entries(world, "WHERE status <> '${SyncableStatus.DISCARDED}'")
        val ids = world.driver.rows("SELECT id FROM sync_notice").map { it.getValue("id")!!.toLong() }
        val isSeen = world.notices.markSeen(ids.toSet()).isSome()
        val notDismissed = listOf(ConvergenceProblem(Check.NOTHING_WAITS, "${world.deviceId} could not dismiss its notices"))
        return found(world, Check.NOTHING_WAITS, waiting) +
            notDismissed.takeUnless { isSeen }.orEmpty() +
            found(world, Check.NOTHING_WAITS, entries(world, "").takeIf { isSeen && waiting.isEmpty() }.orEmpty()) +
            found(world, Check.NO_OPEN_BATCH, world.driver.rows("SELECT id, seq FROM sync_batch")) +
            found(world, Check.NOTHING_PARKED, parked(world)) +
            found(world, Check.SYNC_STATE, badState(world))
    }

    suspend fun differentEpochs(worlds: List<SyncWorld>): List<ConvergenceProblem> {
        val epochs = worlds.map { it.driver.value("SELECT epoch FROM sync_state") }
        val isOne = epochs.distinct().size == 1 && epochs.first() != null
        return if (isOne) emptyList() else listOf(ConvergenceProblem(Check.SYNC_STATE, "epochs $epochs"))
    }

    private suspend fun entries(world: SyncWorld, where: String) =
        world.driver.rows("SELECT collection, k1, k2, k3, status, last_error FROM syncable $where ORDER BY id")

    /** Without the body, which is long. */
    private suspend fun parked(world: SyncWorld) =
        world.driver.rows("SELECT row_key, rev, reason FROM sync_parked WHERE reason <> '${ParkReason.LOST_CRITERION}' ORDER BY row_key")

    private suspend fun badState(world: SyncWorld) = world.driver.rows("SELECT capture, uid, device_id FROM sync_state")
        .filter { it != mapOf("capture" to "1", "uid" to world.uid, "device_id" to world.currentDeviceId) }

    private fun found(world: SyncWorld, check: Check, rows: List<Map<String, String?>>) =
        rows.map { ConvergenceProblem(check, "${world.deviceId} $it") }
}
