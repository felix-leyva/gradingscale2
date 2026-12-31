package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.NoticeKind

/** Counts what a run ended with, before the notices are dismissed. */
internal object Outcomes {
    private const val KEPT_LEVELS = "rubric WHERE level_mode_type = 'ONE_PER_GRADE' AND id IN (SELECT rubric_id FROM custom_level)"
    private val outcomeOfNotice = mapOf(
        NoticeKind.GRADES_SET_ASIDE to Tally.SET_ASIDE,
        NoticeKind.CLASS_IS_BACK to Tally.CLASS_BACK,
        NoticeKind.RUBRIC_COMBINED to Tally.COMBINED,
    )

    suspend fun count(worlds: List<SyncWorld>, ledger: TeacherLedger, tally: Tally) {
        val kinds = worlds.flatMap { world -> world.driver.rows("SELECT kind FROM sync_notice").map { it["kind"] } }
        outcomeOfNotice.forEach { (kind, outcome) -> if (kind.name in kinds) tally.count(outcome) }
        if (worlds.any { it.hasRow(KEPT_LEVELS) }) tally.count(Tally.KEPT_LEVELS)
        val livingRubrics = StoredTables.of(worlds.first()).rubrics.keys.map { SyncRowSamples.key(SyncCollectionType.Rubrics, it) }
        if (livingRubrics.any { it in ledger.deleted }) tally.count(Tally.RUBRIC_BACK)
        val isAlive = listOf("criterion_grade", "evaluation", "class_student").all { worlds.first().hasRow(it) }
        if (isAlive) tally.count(Tally.LIVING_END)
    }

    /** Two devices at once: only then does sync have to join the work of both. */
    suspend fun isUnsentOnTwo(worlds: List<SyncWorld>): Boolean = worlds.count { isUnsent(it) } >= 2

    suspend fun isUnsent(world: SyncWorld): Boolean = world.hasRow("syncable WHERE status = 'PENDING'")

    private suspend fun SyncWorld.hasRow(source: String): Boolean = driver.rows("SELECT 1 FROM $source LIMIT 1").isNotEmpty()
}
