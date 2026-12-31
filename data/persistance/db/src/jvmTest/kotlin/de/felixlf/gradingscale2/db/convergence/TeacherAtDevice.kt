package de.felixlf.gradingscale2.db.convergence

import arrow.core.Option
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlin.test.assertTrue

/**
 * The teacher in front of one device. Changes go through the DAOs, like those of the app, and into the [ledger]. [interlude]:
 * what the device may do while an "Undo" is still on the screen. It reads without flows, which in virtual time would let the
 * sync worker run between a look and the change.
 */
internal class TeacherAtDevice(
    val world: SyncWorld,
    val ledger: TeacherLedger,
    val choices: Choices,
    val interlude: suspend () -> String = { "" },
) {
    /** Whether a synced table changed: some DAO calls succeed and write nothing. */
    var hasChanged = false
        private set

    /** Returns whether anything changed. [reason]: see [LossReason]. */
    suspend fun save(reason: LossReason = LossReason.NONE, write: suspend SyncWorld.() -> Option<*>): Boolean {
        val before = StoredTables.of(world)
        val result = world.write()
        val after = StoredTables.of(world)
        val isChanged = before != after
        assertTrue(result.isSome() || !isChanged, "a refused change must write nothing")
        if (isChanged) ledger.record(world.deviceId, before, after, reason)
        hasChanged = hasChanged || isChanged
        return isChanged
    }

    /** Sorted, for [Choices.pick]. */
    suspend fun ids(table: String, where: String = "1"): List<String> = column("SELECT id FROM $table WHERE $where ORDER BY id")

    suspend fun column(query: String): List<String> = world.driver.rows(query).map { it.values.single()!! }

    suspend fun pick(table: String): String? = choices.pick(ids(table))

    suspend fun rubric(id: String): Rubric? = world.inStore {
        val row = localRows.read(SyncRowSamples.key(SyncCollectionType.Rubrics, id)) as? LocalRow.Present
        (row?.item as? SyncItem.Rubric)?.rubric
    }

    suspend fun rubricOf(evaluationId: String): Rubric? =
        rubric(column("SELECT rubric_id FROM evaluation WHERE id = '$evaluationId'").single())

    /** Of the scale; empty if it is not stored. */
    suspend fun gradeIds(scaleId: String): List<String> = column("SELECT uuid FROM grade WHERE scale_id = '$scaleId' ORDER BY uuid")

    /** What a grade can be. Empty: its scale is gone and nobody could keep the levels. */
    suspend fun levelKeys(rubric: Rubric): List<String> = when (val mode = rubric.levelMode) {
        is LevelMode.Custom -> mode.levels.map { it.id }.sorted()
        LevelMode.OnePerGrade -> gradeIds(rubric.gradeScaleId).ifEmpty { rubric.deletedScaleLevels.map { it.id }.sorted() }
    }
}
