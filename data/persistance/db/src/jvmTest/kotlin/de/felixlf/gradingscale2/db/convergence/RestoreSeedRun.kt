package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.db.restore.AccountRestore
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random

/**
 * One seed of #117: random work, a backup somewhere in it, more work, then all devices go offline, work on, and the account is
 * restored meanwhile. In the end all have the backup and what they had not sent.
 *
 * What the restore takes back is no work of the teacher and would look lost. So the [TeacherLedger] of the check begins with the
 * restored account, and gets the rest as one change of a teacher who took it back.
 */
internal class RestoreSeedRun(
    private val group: DeviceGroup,
    private val uid: String,
    private val before: TeacherLedger,
    private val tally: Tally,
    seed: Int,
) {
    private val choices = Choices(Random(seed))
    private val restore = AccountRestore(group.server.admin, uid)

    private var rubricsAtRisk = emptySet<String>()

    suspend fun problems(): List<ConvergenceProblem> {
        group.start(before, choices)
        val backup = workWithBackup()
        val unrest = Settling(group.devices, group.server).settle()
        if (unrest.isNotEmpty()) return unrest

        restore.run(backup, rowsPerPart = choices.random.nextInt(1, MOST_ROWS_PER_PART))
        before.steps += "restored"
        val ledger = ledgerOfRestore()
        workOffline(ledger)
        return group.ending(ledger, tally).problems().filterNot(::isLevelLossOfRestore)
    }

    /** The backup is what the server has at that moment, also if a device has unsent work then. */
    private suspend fun workWithBackup(): JsonObject {
        work(FEWEST_STEPS)
        before.steps += "backup"
        val backup = restore.backup()
        work(MOST_STEPS)
        return backup
    }

    private suspend fun work(steps: Int) {
        val teacher = RandomTeacher(before, choices, tally) { "nothing" }
        repeat(steps) {
            teacher.act(anyDevice().world)
            if (choices.isChance(oneIn = 2)) anyDevice().round()
            if (choices.isChance(oneIn = 3)) group.server.advanceTime(Settling.PAST_OVERLAP_MS)
            group.look(before)
        }
    }

    /** They do not know of the restore yet, so for them it is the same as before it. */
    private suspend fun workOffline(ledger: TeacherLedger) {
        val teacher = RandomTeacher(ledger, choices, tally) { "nothing" }
        repeat(choices.random.nextInt(MOST_OFFLINE_STEPS)) { teacher.act(anyDevice().world) }
        before.steps += ledger.steps
        if (Outcomes.isUnsentOnTwo(group.worlds)) tally.count(Tally.BOTH_UNSENT)
    }

    private suspend fun ledgerOfRestore(): TeacherLedger = SyncWorld.open(group.server.fakeOrOwn(), uid, "reader").use { reader ->
        check(ConvergenceDevice(reader, UnreliableTransport(group.server.transport(reader))).pull() == "ok")
        val (now, restored) = listOf(group.worlds.first(), reader).map { StoredTables.of(it) }
        if ((now.keys - restored.keys).isNotEmpty()) tally.count(Tally.RESTORE_DELETED)
        if ((restored.keys - now.keys).isNotEmpty()) tally.count(Tally.RESTORE_REVIVED)
        rubricsAtRisk = rubricsAtRisk(now, restored, reader)
        TeacherLedger().also { ledger ->
            ledger.rubricDeletions.evaluationsOutside = group.evaluationPlaces::outside
            // First what there was, or nobody could say later to which scale a deleted grade belonged
            ledger.record(RubricDeletions.RESTORE, now, now, LossReason.NONE)
            LossReason.entries.forEach { ledger.record(RubricDeletions.RESTORE, now, restored, it) }
            group.look(ledger)
        }
    }

    /**
     * Known limit (`core/sync/AGENTS.md`): a rubric that uses a deleted scale has no levels if no device could leave it a copy.
     * That is so if the backup was made between the deletion and the copy, or if the scale is deleted by a teacher who does not
     * know yet that the restore has put the rubric back on it.
     */
    private suspend fun rubricsAtRisk(now: StoredTables, restored: StoredTables, reader: SyncWorld): Set<String> {
        fun StoredTables.levelSources() = of(SyncedTable.RUBRIC).associate { it["id"]!! to (it["grade_scale_id"] to it["level_mode_type"]) }
        val before = now.levelSources()
        val moved = restored.levelSources().filter { (id, source) -> before[id] != source }.keys
        val withoutLevels = RuleCheck.problems(reader).filter { it.check == Check.LEVELS_KEPT }
        return moved + restored.levelSources().keys.filter { id -> withoutLevels.any { it.isAbout(id) } }
    }

    private fun isLevelLossOfRestore(problem: ConvergenceProblem) =
        problem.check == Check.LEVELS_KEPT && rubricsAtRisk.any { problem.isAbout(it) }

    private fun ConvergenceProblem.isAbout(rubricId: String) = "id=$rubricId," in detail

    private fun anyDevice(): ConvergenceDevice = checkNotNull(choices.pick(group.devices))

    private companion object {
        const val FEWEST_STEPS = 5
        const val MOST_STEPS = 10
        const val MOST_OFFLINE_STEPS = 10
        const val MOST_ROWS_PER_PART = 60
    }
}
