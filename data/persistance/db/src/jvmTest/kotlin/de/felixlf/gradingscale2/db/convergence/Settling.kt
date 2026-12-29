package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.sync.RoundResult

/** Good rounds on all devices until nobody has anything to do any more. */
internal class Settling(private val devices: List<ConvergenceDevice>, private val server: ConvergenceServer) {
    suspend fun settle(): List<ConvergenceProblem> {
        var before = emptyList<Any>()
        repeat(MOST_PASSES) {
            devices.forEach { it.round() }
            // More than the overlap of a pull: a row that a device has missed does not come again by itself.
            server.advanceTime(PAST_OVERLAP_MS)
            val now = everything()
            if (now == before) return unfinishedRounds()
            before = now
        }
        return listOf(ConvergenceProblem(Check.REST, "still changing after $MOST_PASSES passes over all devices"))
    }

    private fun unfinishedRounds() = devices.filter { it.lastResult != RoundResult.Done }
        .map { ConvergenceProblem(Check.LAST_ROUND_DONE, "${it.world.deviceId} ended with ${it.lastResult}") }

    /** `sync_row` has the `rev` of every row of the server that a device knows. */
    private suspend fun everything(): List<Any> = devices.flatMap { device ->
        val driver = device.world.driver
        listOf(
            StoredTables.of(device.world),
            driver.rows("SELECT * FROM syncable ORDER BY id"),
            driver.rows("SELECT * FROM sync_row ORDER BY collection, k1, k2, k3"),
        )
    }

    companion object {
        const val PAST_OVERLAP_MS = 20_000L
        private const val MOST_PASSES = 12
    }
}
