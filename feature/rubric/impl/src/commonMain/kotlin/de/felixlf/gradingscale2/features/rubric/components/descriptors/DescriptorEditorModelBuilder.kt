package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Builds the shared [DescriptorEditorModel] once per input change, outside composition-sensitive code. */
internal object DescriptorEditorModelBuilder {
    private const val PATH_SEPARATOR = " › "

    /** First non-blank match per cell, the same rule as DescriptorResolver, so editing and grading agree. */
    fun build(
        criteria: ImmutableList<Criterion>,
        levels: ImmutableList<RubricLevel>,
        descriptors: ImmutableList<Descriptor>,
    ): DescriptorEditorModel {
        val sharesById = GradeShareCalculator.breakdown(criteria).orderedShares.associate { it.id to it.shareOfTotal }
        val writtenDescriptors = descriptors.filter { it.text.isNotBlank() }
        val rowBuilder = LeafRowBuilder(levels = levels, writtenDescriptors = writtenDescriptors, sharesById = sharesById)
        return DescriptorEditorModel(
            columns = levels.mapIndexed { index, level -> DescriptorLevelColumn.from(level, index) }.toImmutableList(),
            groups = criteria.map { main -> groupOf(main, sharesById.getValue(main.id), rowBuilder) }.toImmutableList(),
        )
    }

    private fun groupOf(main: Criterion, mainShare: Double, rowBuilder: LeafRowBuilder): DescriptorCriterionGroup {
        val leaves = if (main.isLeaf) {
            persistentListOf(rowBuilder.rowOf(criterion = main, path = main.name, isSubCriterion = false))
        } else {
            main.subCriteria.map { sub ->
                rowBuilder.rowOf(criterion = sub, path = main.name + PATH_SEPARATOR + sub.name, isSubCriterion = true)
            }.toImmutableList()
        }
        return DescriptorCriterionGroup(
            mainCriterionId = main.id,
            mainName = main.name,
            shareOfTotal = mainShare,
            hasHeader = !main.isLeaf,
            leaves = leaves,
        )
    }

    private class LeafRowBuilder(
        private val levels: ImmutableList<RubricLevel>,
        private val writtenDescriptors: List<Descriptor>,
        private val sharesById: Map<String, Double>,
    ) {
        fun rowOf(criterion: Criterion, path: String, isSubCriterion: Boolean): DescriptorLeafRow {
            val ownDescriptors = writtenDescriptors.filter { it.criterionId == criterion.id }
            return DescriptorLeafRow(
                criterionId = criterion.id,
                name = criterion.name,
                path = path,
                isSubCriterion = isSubCriterion,
                shareOfTotal = sharesById.getValue(criterion.id),
                texts = levels.map { level -> ownDescriptors.firstOrNull { it.levelKey == level.key }?.text.orEmpty() }
                    .toImmutableList(),
            )
        }
    }
}
