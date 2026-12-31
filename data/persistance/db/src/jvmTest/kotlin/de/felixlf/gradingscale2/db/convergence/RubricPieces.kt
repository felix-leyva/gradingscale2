package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** What of a rubric can get lost: [levels] are only its own ones. The ids tell which piece it is, whatever its name or weight. */
internal data class RubricPieces(
    val criteria: Set<String> = emptySet(),
    val leaves: Set<String> = emptySet(),
    val levels: Set<String> = emptySet(),
    val texts: Set<TextPlace> = emptySet(),
) {
    operator fun plus(other: RubricPieces) =
        RubricPieces(criteria + other.criteria, leaves + other.leaves, levels + other.levels, texts + other.texts)

    operator fun minus(other: RubricPieces) =
        RubricPieces(criteria - other.criteria, leaves - other.leaves, levels - other.levels, texts - other.texts)

    companion object {
        fun of(rubric: Rubric) = RubricPieces(
            criteria = rubric.criteria.flatMap { main -> listOf(main.id) + main.subCriteria.map { it.id } }.toSet(),
            leaves = rubric.leafCriterionIds,
            levels = (rubric.levelMode as? LevelMode.Custom)?.levels.orEmpty().map { it.id }.toSet(),
            texts = rubric.descriptors.map { TextPlace(it.criterionId, it.levelKey) }.toSet(),
        )
    }
}
