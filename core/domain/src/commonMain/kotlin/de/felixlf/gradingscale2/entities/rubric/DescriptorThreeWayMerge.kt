package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** The descriptor part of [RubricThreeWayMerge]: every cell of criterion and level is merged on its own. */
internal object DescriptorThreeWayMerge {
    /**
     * [merged] is the structure that won. Texts of criteria that are not graded in it are dropped, and so are texts of
     * levels that some version had and it has not. A text on a level that no version has is stored data that this merge
     * did not make, so it stays.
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
        val lostLevelKeys = merged.levelKeys
            ?.let { kept -> listOf(base, local, server).flatMap { it.levelKeys.orEmpty() }.toSet() - kept }
            .orEmpty()
        return (local.texts.keys + server.texts.keys)
            .filter { it.criterionId in merged.leafCriterionIds && it.levelKey !in lostLevelKeys }
    }
}
