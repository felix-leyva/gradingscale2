package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import kotlinx.serialization.json.JsonElement

/** Rounds in which something goes wrong. [actElsewhere]: something that another device does in the middle of one. */
internal class FaultyRounds(
    private val server: ConvergenceServer,
    private val ledger: TeacherLedger,
    private val choices: Choices,
    private val tally: Tally,
    private val actElsewhere: suspend (ConvergenceDevice) -> Unit,
) {
    /** Those with pages twice: most pulls have only one page, however small. */
    private val faults = listOf(Fault.SMALL_PAGE, Fault.ACTION_BETWEEN_PAGES) +
        (Fault.entries - onlyOfWorker).filter { it != Fault.REFUSED_PUSH || server.fake != null }

    /** Half of the rounds are good ones. */
    suspend fun round(device: ConvergenceDevice) {
        val fault = if (choices.random.nextBoolean()) null else choices.pick(faults)
        val end = when (fault) {
            Fault.WRITE_KILL -> killedAtWrite(device)
            Fault.REFUSED_PUSH -> refused(device)
            else -> overBadLine(device, fault)
        }
        ledger.steps += "${device.world.deviceId}: round with ${fault ?: "no fault"}: $end"
    }

    suspend fun deliverHeld(device: ConvergenceDevice) {
        val outcomes = device.line.deliverHeld()
        if (outcomes.isNotEmpty()) tally.count(Fault.LATE_COPY)
        ledger.steps += "${device.world.deviceId}: late copies arrive: $outcomes"
    }

    private suspend fun overBadLine(device: ConvergenceDevice, fault: Fault?): String {
        val line = device.line
        line.disarm()
        when (fault) {
            null -> Unit
            Fault.OFFLINE -> line.isOffline = true
            Fault.LATE_COPY -> line.holdNextPush()
            Fault.SMALL_PAGE -> line.pageLimit = choices.random.nextInt(1, SMALL_PAGE)
            Fault.ACTION_BETWEEN_PAGES -> actBetweenPages(device)
            else -> line.arm(fault, requestsBefore = choices.random.nextInt(REQUESTS_OF_A_ROUND))
        }
        val end = try {
            "${device.round()}"
        } catch (_: AppStopped) {
            "killed"
        }
        if (fault in line.effects) tally.count(checkNotNull(fault))
        val effects = line.effects.toList()
        line.disarm()
        return "$end, effects $effects"
    }

    private fun actBetweenPages(device: ConvergenceDevice) {
        device.line.pageLimit = choices.random.nextInt(1, SMALL_PAGE)
        device.line.onPage = { isLast ->
            if (!isLast) {
                device.line.onPage = {}
                device.line.effects += Fault.ACTION_BETWEEN_PAGES
                actElsewhere(device)
            }
        }
    }

    /** Nothing is thrown: every later write fails too, so the round cannot do anything more. */
    private suspend fun killedAtWrite(device: ConvergenceDevice): String {
        val writesLeft = choices.random.nextInt(WRITES_OF_A_ROUND)
        val isHit = device.world.stoppingAtWrite(writesLeft) { device.round() }
        if (isHit) tally.count(Fault.WRITE_KILL)
        return "${device.lastResult}, stopped after $writesLeft writes: $isHit"
    }

    /** Never a scale or its grades: grades that an earlier pull deleted leave no levels to copy (known limit of `:core:sync`). */
    private suspend fun refused(device: ConvergenceDevice): String {
        val fake = checkNotNull(server.fake)
        val unlucky = choices.random.nextInt(ONE_ROW_IN)
        val hits = sortedSetOf<String>()
        fake.refusesRow = { rowKey: String, _: JsonElement ->
            val isHit = !rowKey.startsWith("grade") && Math.floorMod(rowKey.hashCode(), ONE_ROW_IN) == unlucky
            isHit.also { if (it) hits += rowKey }
        }
        val end = device.round()
        fake.refusesRow = { _, _ -> false }
        device.rememberRefused()
        if (hits.isNotEmpty()) tally.count(Fault.REFUSED_PUSH)
        return "$end, refused $hits"
    }

    companion object {
        private val onlyOfWorker = setOf(Fault.HIDDEN, Fault.APP_KILLED)
        private const val SMALL_PAGE = 4
        private const val REQUESTS_OF_A_ROUND = 8
        const val WRITES_OF_A_ROUND = 40
        private const val ONE_ROW_IN = 5

        /** Returns whether a write failed in [work]. */
        suspend fun SyncWorld.stoppingAtWrite(writesLeft: Int, work: suspend () -> Unit): Boolean {
            driver.writes.clear()
            driver.writesLeft = writesLeft
            work()
            driver.writesLeft = Int.MAX_VALUE
            return driver.writes.size > writesLeft
        }
    }
}
