package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Design rule: first 3 criteria with empty cells in rubric order, names for ≤ 3 empty levels, then "and n more". */
internal object MissingDescriptorsSummaryBuilder {
    const val MAX_ENTRIES: Int = 3
    const val MAX_NAMED_LEVELS: Int = 3

    fun build(
        cells: ImmutableList<DescriptorCell>,
        criteria: ImmutableList<Criterion>,
        levels: ImmutableList<RubricLevel>,
    ): MissingDescriptorsSummary {
        val emptyKeysByCriterion = cells.groupBy({ it.criterionId }, { it.levelKey })
        val entries = criteria
            .flatMap { main -> if (main.isLeaf) listOf(main) else main.subCriteria }
            .mapNotNull { leaf -> emptyKeysByCriterion[leaf.id]?.let { keys -> entryOf(leaf, keys.toSet(), levels) } }
        return MissingDescriptorsSummary(
            totalEmpty = cells.size,
            entries = entries.take(MAX_ENTRIES).toImmutableList(),
            moreCriteriaCount = (entries.size - MAX_ENTRIES).coerceAtLeast(0),
            isGradeMode = levels.isNotEmpty() && levels.all { it.grade != null },
        )
    }

    private fun entryOf(leaf: Criterion, emptyKeys: Set<String>, levels: ImmutableList<RubricLevel>): MissingDescriptorsSummary.Entry {
        val emptyLevels = levels.filter { it.key in emptyKeys }
        return MissingDescriptorsSummary.Entry(
            criterionName = leaf.name,
            emptyLevelLabels = emptyLevels.takeIf { it.size <= MAX_NAMED_LEVELS }?.map { it.name }?.toImmutableList(),
            emptyCount = emptyLevels.size,
        )
    }
}
