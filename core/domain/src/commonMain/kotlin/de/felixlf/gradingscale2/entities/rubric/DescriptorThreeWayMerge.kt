package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** The descriptor part of [RubricThreeWayMerge]: every cell of criterion and level is merged on its own. */
internal object DescriptorThreeWayMerge {
    /**
     * [merged] is the structure that won. Texts of criteria that are not graded in it are dropped, and so are texts of
     * levels that lost, also when nobody can name the levels that won: left behind, they would make [RubricScaleRule] take
     * the scale for another one with the same id. A text on a level that no version can name and that a version with the
     * levels of [merged] has is stored data that this merge did not make, so it stays.
     */
    fun merge(
        base: DescriptorSide,
        local: DescriptorSide,
        server: DescriptorSide,
        merged: DescriptorSide,
        rubricId: String,
    ): PersistentList<Descriptor> {
        return keptCells(base, local, server, merged)
            .mapNotNull { cell ->
                val text = RubricThreeWayMerge.pick(base.texts[cell], local.textOf(cell, base), server.textOf(cell, base))
                text?.let { Descriptor(rubricId = rubricId, criterionId = cell.criterionId, levelKey = cell.levelKey, text = it) }
            }
            .toPersistentList()
    }

    /** The cells with a text here or on the server that have a place in [merged]. [RubricMergeReport] judges the same ones. */
    fun keptCells(
        base: DescriptorSide,
        local: DescriptorSide,
        server: DescriptorSide,
        merged: DescriptorSide,
    ): List<DescriptorCell> {
        val lostLevelKeys = lostLevelKeys(listOf(base, local, server), merged)
        return (local.texts.keys + server.texts.keys)
            .filter { it.criterionId in merged.leafCriterionIds && it.levelKey !in lostLevelKeys }
    }

    /**
     * While the levels of [merged] are unknown, a version of the same source is no proof against a key: its copy of the levels
     * may be the only one that names it.
     */
    private fun lostLevelKeys(versions: List<DescriptorSide>, merged: DescriptorSide): Set<String> {
        val (sameSource, foreign) = versions.partition { it.levelSource == merged.levelSource }
        val replacedLevels = (if (merged.levelKeys == null) foreign else versions).flatMap { it.levelKeys.orEmpty() }
        val foreignTexts = foreign.flatMap { it.usedLevelKeys } - sameSource.flatMap { it.usedLevelKeys }.toSet()
        return (replacedLevels + foreignTexts).toSet() - merged.levelKeys.orEmpty()
    }
}
