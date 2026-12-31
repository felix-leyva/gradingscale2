package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncedTable
import de.felixlf.gradingscale2.entities.rubric.RubricPart

/** One rubric as a device has it, from the plain rows of [StoredTables]. */
internal class StoredRubric(row: Map<String, String?>, rowsOf: (SyncedTable) -> List<Map<String, String?>>) {
    private val criteria = rowsOf(SyncedTable.CRITERION)
    private val texts = rowsOf(SyncedTable.DESCRIPTOR)
    private val levels = rowsOf(SyncedTable.CUSTOM_LEVEL)

    private val hasOwnLevels = row["level_mode_type"] == "CUSTOM"

    /** Null: it has levels of its own. */
    val usedScaleId: String? = row["grade_scale_id"].takeUnless { hasOwnLevels }

    /** Own ones or the copy of a deleted scale. */
    val storedLevels: Set<String> = levels.ids()

    val pieces = RubricPieces(
        criteria = criteria.ids(),
        leaves = criteria.ids() - criteria.mapNotNull { it["parent_id"] }.toSet(),
        // The others are copies of a deleted scale, and go when the rubric gets another one
        levels = if (hasOwnLevels) storedLevels else emptySet(),
        texts = texts.map { TextPlace(it["criterion_id"]!!, it["level_key"]!!) }.toSet(),
    )

    /** What a merge takes from one device as a whole; of the texts, only whether any differs. */
    val parts: Map<RubricPart, Set<Any?>> = mapOf(
        RubricPart.Criteria to criteria.toSet(),
        RubricPart.Levels to levels.toSet() + row["grade_scale_id"] + row["level_mode_type"],
        RubricPart.Descriptors to texts.toSet(),
    )

    private fun List<Map<String, String?>>.ids(): Set<String> = map { it["id"]!! }.toSet()
}
