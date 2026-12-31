package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.models.rubric.Student

/** The end of every run. [settle] lets all devices sync until they rest and says what was wrong with that. */
internal class ConvergenceEnding(
    private val worlds: List<SyncWorld>,
    private val check: ConvergenceCheck,
    private val ledger: TeacherLedger,
    private val tally: Tally,
    private val settle: suspend () -> List<ConvergenceProblem>,
) {
    suspend fun problems(): List<ConvergenceProblem> {
        val unrest = settle()
        Outcomes.count(worlds, ledger, tally)
        return unrest + check.problems() + lastEdits()
    }

    /** All that was equal could also be dead: with capture off, or a device that takes nothing over any more. */
    private suspend fun lastEdits(): List<ConvergenceProblem> {
        val pupils = worlds.map { Student("last-${it.deviceId}", "Last of ${it.deviceId}") }
        worlds.zip(pupils) { world, pupil -> check(world.daos.studentDao.upsertStudents(listOf(pupil)).isSome()) }
        val unrest = settle()
        return unrest + worlds.mapNotNull { world ->
            val arrived = world.driver.rows("SELECT name FROM student").map { it["name"] }.toSet()
            val missing = pupils.map { it.name } - arrived
            missing.takeIf { it.isNotEmpty() }?.let { ConvergenceProblem(Check.STILL_IN_SYNC, "${world.deviceId} did not get $it") }
        }
    }
}
