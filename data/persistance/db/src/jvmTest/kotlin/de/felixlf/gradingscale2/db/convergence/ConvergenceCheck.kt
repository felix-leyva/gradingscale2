package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** Everything that must be true when all devices have come to rest. [transport] must be honest, whatever the devices had. */
internal class ConvergenceCheck(
    private val worlds: List<SyncWorld>,
    private val ledger: TeacherLedger,
    private val transport: (SyncWorld) -> SyncTransport,
) {
    /** All problems and not only the first. Presses "OK to all" on every device. */
    suspend fun problems(): List<ConvergenceProblem> {
        val waiting = worlds.flatMap { WaitingCheck.problems(it) }
        val tables = worlds.associate { it.deviceId to StoredTables.of(it) }
        val equality = EqualityCheck.differences(tables) + worlds.flatMap { EqualityCheck.differencesToServer(it, transport(it)) }
        return waiting + WaitingCheck.differentEpochs(worlds) + equality + LossCheck(ledger).problems(tables.values.first()) +
            worlds.flatMap { RuleCheck.problems(it) }
    }
}
