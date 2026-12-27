package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.rubric.DescriptorResolver
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal fun SharedItem.toPreview(): SharedPreview = when (val content = content) {
    is SharedContent.Scale -> SharedPreview.Scale(
        name = meta.name,
        country = meta.country,
        city = meta.city,
        subject = meta.subject,
        sharedBy = meta.sharedBy,
        createdAt = createdAt,
        grades = content.scale.gradeRows(),
    )

    is SharedContent.RubricWithScale -> rubricPreview(content.rubric, content.scale)
}

private fun SharedItem.rubricPreview(rubric: Rubric, scale: GradeScale): SharedPreview.Rubric {
    val levels = Levels.forRubric(rubric, scale)
    val leaves = rubric.criteria.leaves()
    return SharedPreview.Rubric(
        name = meta.name,
        country = meta.country,
        city = meta.city,
        subject = meta.subject,
        sharedBy = meta.sharedBy,
        createdAt = createdAt,
        grades = scale.gradeRows(),
        scaleName = scale.gradeScaleName,
        criteria = rubric.criteria.flatMap { main -> main.rows() }.toImmutableList(),
        descriptors = leaves.map { leaf ->
            SharedDescriptorGroup(
                criterionId = leaf.id,
                criterionName = leaf.name,
                texts = levels.map { level ->
                    val resolved = DescriptorResolver.resolve(rubric.descriptors, leaf.id, level)
                    SharedDescriptorText(level = level.name, text = resolved.text.takeUnless { resolved.isFallback })
                }.toImmutableList(),
            )
        }.toImmutableList(),
        writtenDescriptors = leaves.sumOf { DescriptorResolver.writtenCount(rubric.descriptors, it.id, levels) },
        possibleDescriptors = leaves.size * levels.size,
    )
}

private fun Criterion.rows(): List<SharedCriterionRow> =
    listOf(SharedCriterionRow(id, name, weight, isSub = false)) +
        subCriteria.map { SharedCriterionRow(it.id, it.name, it.weight, isSub = true) }

private fun GradeScale.gradeRows(): ImmutableList<SharedGradeRow> =
    sortedGrades.map { SharedGradeRow(it.namedGrade, it.percentage) }.toImmutableList()
