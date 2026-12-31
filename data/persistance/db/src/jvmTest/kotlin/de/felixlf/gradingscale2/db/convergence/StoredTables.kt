package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/** The synced tables of one device as they are now. In plain SQL, so that neither a DAO nor the engine is its own proof. */
internal data class StoredTables(private val rows: Map<SyncedTable, Set<Map<String, String?>>>) {
    val keys: Set<RowKey> = rows.flatMap { (table, stored) -> stored.map(table::keyOf) }.toSet()

    /** What the teacher chose, by the key of the cell. */
    val gradeValues: Map<RowKey, String> = rows.getValue(SyncedTable.CRITERION_GRADE)
        .associate { SyncedTable.CRITERION_GRADE.keyOf(it) to "${it["level_key"]} ${it["exact_percent"]}" }

    val rubricOfEvaluation: Map<String, String> = rows.getValue(SyncedTable.EVALUATION).associate { it["id"]!! to it["rubric_id"]!! }

    val scaleOfGrade: Map<String, String> = rows.getValue(SyncedTable.GRADE).associate { it["uuid"]!! to it["scale_id"]!! }

    val rubrics: Map<String, StoredRubric> = SyncedTable.entries.filter { it.collection == SyncCollectionType.Rubrics }
        .associateWith { table -> rows.getValue(table).groupBy { table.keyOf(it).components.single() } }
        .let { rowsById ->
            rowsById.getValue(SyncedTable.RUBRIC).mapValues { (id, row) ->
                StoredRubric(row.single()) { table -> rowsById.getValue(table)[id].orEmpty() }
            }
        }

    /** On which a text can stand: the rubric's own levels, or the grades of its scale. */
    fun levelKeysOf(rubricId: String): Set<String> = rubrics.getValue(rubricId).let { rubric ->
        rubric.pieces.levels + scaleOfGrade.filterValues { it == rubric.usedScaleId }.keys
    }

    fun of(table: SyncedTable): Set<Map<String, String?>> = rows.getValue(table)

    companion object {
        suspend fun of(world: SyncWorld) =
            StoredTables(SyncedTable.entries.associateWith { world.driver.rows("SELECT * FROM ${it.table}").toSet() })
    }
}
