package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** One version of a rubric as [DescriptorThreeWayMerge] sees it. [levelKeys] is null when its levels are unknown. */
internal class DescriptorSide(
    val leafCriterionIds: Set<String>,
    val levelKeys: Set<String>?,
    val texts: Map<DescriptorCell, String>,
) {
    /**
     * The text this side stands for. When the side removed the whole criterion or level of [cell], the missing text is no
     * decision about this text: it counts as unchanged, so it survives if the other side's structure wins.
     */
    fun textOf(cell: DescriptorCell, base: DescriptorSide): String? =
        texts[cell] ?: base.texts[cell]?.takeIf { base.hasRoomFor(cell) && !hasRoomFor(cell) }

    private fun hasRoomFor(cell: DescriptorCell): Boolean =
        cell.criterionId in leafCriterionIds && levelKeys?.contains(cell.levelKey) != false

    companion object {
        fun of(rubric: Rubric, gradeScales: List<GradeScale>): DescriptorSide = DescriptorSide(
            leafCriterionIds = rubric.leafCriterionIds,
            levelKeys = levelKeysOf(rubric, gradeScales),
            texts = rubric.descriptors.associate { DescriptorCell(it.criterionId, it.levelKey) to it.text },
        )

        private fun levelKeysOf(rubric: Rubric, gradeScales: List<GradeScale>): Set<String>? {
            val keys = when (val levelMode = rubric.levelMode) {
                is LevelMode.Custom -> levelMode.levels.map { it.id }
                LevelMode.OnePerGrade -> rubric.deletedScaleLevels.map { it.id }.ifEmpty {
                    gradeScales.firstOrNull { it.id == rubric.gradeScaleId }?.grades?.map { it.uuid }.orEmpty()
                }
            }
            return keys.toSet().takeIf { it.isNotEmpty() }
        }
    }
}
