package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import kotlin.random.Random

/**
 * One seed of random work and rounds with faults on [group]. The seed alone decides everything. With [hasFalseResets] a device is now
 * and then taken for an old copy (#117) although it is none, so none of its work may get lost.
 */
internal class RoundsRun(
    private val group: DeviceGroup,
    private val ledger: TeacherLedger,
    private val tally: Tally,
    seed: Int,
    private val hasFalseResets: Boolean = false,
) {
    private val choices = Choices(Random(seed))
    private val teacher = RandomTeacher(ledger, choices, tally, ::interlude)
    private val rounds = FaultyRounds(group.server, ledger, choices, tally, ::actElsewhere)

    suspend fun problems(): List<ConvergenceProblem> {
        group.start(ledger, choices)
        var wasUnsentOnTwo = false
        repeat(choices.random.nextInt(FEWEST_STEPS, MOST_STEPS + 1)) {
            step()
            wasUnsentOnTwo = wasUnsentOnTwo || Outcomes.isUnsentOnTwo(group.worlds)
        }
        if (wasUnsentOnTwo) tally.count(Tally.BOTH_UNSENT)
        ledger.steps += "all faults end"
        group.devices.forEach { endFaults(it) }
        group.server.advanceTime(Settling.PAST_OVERLAP_MS)
        return group.ending(ledger, tally).problems()
    }

    private suspend fun step() {
        teacher.act(anyDevice().world)
        group.look(ledger)
        if (hasFalseResets && choices.isChance(oneIn = 6)) resetFalsely(anyDevice())
        if (choices.isChance(oneIn = 3)) rounds.round(anyDevice())
        val late = group.devices.filter { it.line.hasHeldCopies }
        if (late.isNotEmpty() && choices.isChance(oneIn = 4)) rounds.deliverHeld(late.first())
        if (choices.isChance(oneIn = 3)) group.server.advanceTime(Settling.PAST_OVERLAP_MS)
        group.look(ledger)
    }

    private suspend fun resetFalsely(device: ConvergenceDevice) {
        if (Outcomes.isUnsent(device.world)) tally.count(Tally.RESET_UNSENT)
        ledger.noteFalseOldCopy(device.world)
        device.beTakenForOldCopy(group.server::transport)
        ledger.steps += "${device.world.deviceId}: taken for an old copy, now ${device.world.currentDeviceId}"
    }

    private suspend fun endFaults(device: ConvergenceDevice) {
        device.line.disarm()
        if (device.line.hasHeldCopies) rounds.deliverHeld(device)
        device.saveRefusedAgain()
    }

    private fun anyDevice(): ConvergenceDevice = checkNotNull(choices.pick(group.devices))

    /** While "Undo" is on the screen: nothing, only the pull of a round, or all of it. */
    private suspend fun interlude(world: SyncWorld): String {
        val device = group.devices.single { it.world === world }
        val end = when (choices.random.nextInt(3)) {
            0 -> "nothing"
            1 -> "pull ${device.pull()}"
            else -> "round ${device.round()}"
        }
        group.look(ledger)
        return end
    }

    /** Another device works and syncs while [device] waits for the next page. If there is none, the teacher works on this one. */
    private suspend fun actElsewhere(device: ConvergenceDevice) {
        val other = choices.pick(group.devices - device) ?: return teacher.act(device.world)
        teacher.act(other.world)
        ledger.steps += "${other.world.deviceId}: round between two pages of ${device.world.deviceId}: ${other.round()}"
    }

    private companion object {
        const val FEWEST_STEPS = 8
        const val MOST_STEPS = 30
    }
}
