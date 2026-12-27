package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableMap

/** What the evaluations of rubric [fromId] have to follow. */
internal class RubricMove(
    val fromId: String,
    val toId: String,
    val criterionIds: ImmutableMap<String, String>,
    val levelKeys: ImmutableMap<String, String>,
) {
    fun apply(grade: SyncItem.CriterionGrade): SyncItem.CriterionGrade = grade.copy(
        criterionId = criterionIds[grade.criterionId] ?: grade.criterionId,
        levelKey = levelKeys[grade.levelKey] ?: grade.levelKey,
    )
}
