package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.AcceptedTerms.acceptTerms
import de.felixlf.gradingscale2.db.OneDispatcher
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import kotlinx.coroutines.Dispatchers

/** The devices `d1`, `d2`… of one teacher that sync when a test says so. */
internal class DeviceGroup private constructor(val devices: List<ConvergenceDevice>, val server: ConvergenceServer) : AutoCloseable {
    val worlds: List<SyncWorld> = devices.map { it.world }
    val evaluationPlaces = EvaluationPlaces(worlds, server)

    /** The first device has the start data and all others got it by sync. */
    suspend fun start(ledger: TeacherLedger, choices: Choices) {
        ledger.rubricDeletions.lookIn(evaluationPlaces)
        StartData.store(TeacherAtDevice(worlds.first(), ledger, choices))
        devices.forEach { it.round() }
        look(ledger)
    }

    suspend fun look(ledger: TeacherLedger) = worlds.forEach { ledger.look(it) }

    fun ending(ledger: TeacherLedger, tally: Tally) =
        ConvergenceEnding(worlds, ConvergenceCheck(worlds, ledger, server::transport), ledger, tally) {
            Settling(devices, server).settle().also { look(ledger) }
        }

    override fun close() = worlds.forEach { it.close() }

    companion object {
        /** [lineOf]: the way of a device to the server, for a test in which it lies. */
        suspend fun open(
            server: ConvergenceServer,
            uid: String,
            size: Int,
            lineOf: (SyncWorld) -> SyncTransport = server::transport,
        ): DeviceGroup {
            server.admin.acceptTerms(uid)
            // Everything on the thread of the run, so that a seed repeats it.
            val dispatchers = OneDispatcher(Dispatchers.Unconfined)
            val devices = (1..size).map { number ->
                val world = SyncWorld.open(server.fakeOrOwn(), uid, "d$number", dispatcherProvider = dispatchers)
                ConvergenceDevice(world, UnreliableTransport(lineOf(world)))
            }
            return DeviceGroup(devices, server)
        }
    }
}
