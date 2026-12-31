package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OneDispatcher
import de.felixlf.gradingscale2.db.SelfSyncingDevice
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.convergence.FaultyRounds.Companion.stoppingAtWrite
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One seed with the real worker on two devices in virtual time: nobody calls a round, apps are only opened, hidden and killed. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class WorkerRun private constructor(
    private val phone: WorkingDevice,
    private val laptop: WorkingDevice,
    private val server: FakeConvergenceServer,
    private val scope: TestScope,
    private val ledger: TeacherLedger,
    private val tally: Tally,
    seed: Int,
) {
    private val choices = Choices(Random(seed))
    private val devices = listOf(phone, laptop)
    private val worlds = devices.map { it.world }
    private val teacher = RandomTeacher(ledger, choices, tally) { passSome() }

    private suspend fun problems(): List<ConvergenceProblem> {
        ledger.rubricDeletions.evaluationsOutside = EvaluationPlaces(worlds, server)::outside
        StartData.store(TeacherAtDevice(phone.world, ledger, choices))
        phone.open()
        pass(5.seconds)
        laptop.open()
        pass(1.minutes)
        var wasUnsentOnTwo = false
        repeat(choices.random.nextInt(FEWEST_STEPS, MOST_STEPS + 1)) {
            step()
            wasUnsentOnTwo = wasUnsentOnTwo || Outcomes.isUnsentOnTwo(worlds)
        }
        if (wasUnsentOnTwo) tally.count(Tally.BOTH_UNSENT)
        ledger.steps += "both online and visible"
        return ConvergenceEnding(worlds, ConvergenceCheck(worlds, ledger, server::transport), ledger, tally, ::settle).problems()
    }

    private suspend fun step() {
        val device = checkNotNull(choices.pick(devices))
        teacher.act(device.world)
        val other = checkNotNull(choices.pick(devices))
        when (choices.random.nextInt(10)) {
            0, 1, 2 -> log(other, if (other.toggleOnline()) "online" else "offline")
            3, 4 -> log(other, if (other.toggleVisible()) "visible" else "hidden")
            5 -> other.reopen().also { log(other, "killed and opened again") }
            6 -> other.arm(if (choices.random.nextBoolean()) Fault.LOST_ANSWER else Fault.DROPPED_REQUEST)
            7 -> killAtWrite(other)
        }
        ledger.steps += "time passes: ${passSome()}"
    }

    private suspend fun killAtWrite(device: WorkingDevice) {
        val writesLeft = choices.random.nextInt(FaultyRounds.WRITES_OF_A_ROUND)
        val isHit = device.world.stoppingAtWrite(writesLeft) {
            pass(10.seconds)
            device.kill()
        }
        if (isHit) tally.count(Fault.WRITE_KILL)
        device.open()
        log(device, "killed after $writesLeft writes: $isHit")
    }

    private fun log(device: WorkingDevice, step: String) {
        ledger.steps += "${device.world.deviceId}: $step"
    }

    private suspend fun passSome(): String {
        val duration = checkNotNull(choices.pick(listOf(1.seconds, 5.seconds, 20.seconds, 3.minutes)))
        pass(duration)
        return "$duration"
    }

    /** The clock of the server follows, or every row would stay in the overlap of a pull. */
    private suspend fun pass(duration: Duration) {
        scope.advanceTimeBy(duration)
        scope.runCurrent()
        server.advanceTime(duration.inWholeMilliseconds)
        devices.flatMap { it.takeEffects() }.forEach(tally::count)
        worlds.forEach { ledger.look(it) }
    }

    /** Longer than the longest wait after a failure, and then than the fallback that has to find nothing. */
    private suspend fun settle(): List<ConvergenceProblem> {
        devices.forEach { it.endFaults() }
        pass(15.minutes)
        val before = worlds.map { StoredTables.of(it) }
        pass(11.minutes)
        val unrest = if (before == worlds.map { StoredTables.of(it) }) emptyList() else listOf(ConvergenceProblem(Check.REST, "changed"))
        return unrest + devices.filter { it.device.syncStatus.phase != SyncPhase.Synced }
            .map { ConvergenceProblem(Check.LAST_ROUND_DONE, "${it.world.deviceId} is ${it.device.syncStatus}") }
    }

    companion object {
        private const val FEWEST_STEPS = 8
        private const val MOST_STEPS = 25

        suspend fun problems(scope: TestScope, seed: Int, ledger: TeacherLedger, tally: Tally): List<ConvergenceProblem> {
            val server = FakeConvergenceServer()
            val dispatchers = OneDispatcher(StandardTestDispatcher(scope.testScheduler))

            fun working(world: SyncWorld, runsWhileHidden: Boolean) =
                WorkingDevice(SelfSyncingDevice(world, dispatchers, scope, runsWhileHidden, noticesConnection = seed % 3 != 0))
            return SyncWorld.open(server.fake, deviceId = "d1", dispatcherProvider = dispatchers).use { first ->
                SyncWorld.open(server.fake, deviceId = "d2", dispatcherProvider = dispatchers).use { second ->
                    val phone = working(first, runsWhileHidden = false)
                    val laptop = working(second, runsWhileHidden = true)
                    val run = WorkerRun(phone, laptop, server, scope, ledger, tally, seed)
                    run.problems().also { run.devices.forEach { it.kill() } }
                }
            }
        }
    }
}
