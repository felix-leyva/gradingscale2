package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedContentValidator
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * What exactly goes public. The item's name and subject are replaced by the ones typed into the form, and texts the
 * teacher cannot see in the editor stay at home, because publishing cannot be undone for copies others imported. A
 * rubric's grade scale goes along under its own name, which the form says.
 */
internal object ShareContentRule {
    fun of(item: ShareItem, details: ShareDetails): Either<ShareBlocker, SharedContent> = either {
        val content = when (item) {
            is ShareItem.Scale -> SharedContent.Scale(renamed(item.scale, details.name.trim()))
            is ShareItem.Rubric -> {
                ensure(!item.rubric.isDraft) { ShareBlocker.Draft }
                val scale = ensureNotNull(item.scale) { ShareBlocker.NoScale }
                ensure(isScaleOf(item.rubric, scale)) { ShareBlocker.NoScale }
                SharedContent.RubricWithScale(published(item.rubric, scale, details), scale)
            }
        }
        val problem = SharedContentValidator.problem(content)
        ensure(problem == null) { blockerOf(problem, content) }
        content
    }

    private fun isScaleOf(rubric: Rubric, scale: GradeScale): Boolean =
        rubric.gradeScaleId == scale.id && RubricScaleRule.belongsTo(rubric, scale)

    private fun renamed(scale: GradeScale, name: String): GradeScale = scale.copy(
        gradeScaleName = name,
        grades = scale.grades.map { it.copy(nameOfScale = name) }.toPersistentList(),
    )

    private fun published(rubric: Rubric, scale: GradeScale, details: ShareDetails): Rubric = rubric.copy(
        name = details.name.trim(),
        subject = details.subject.trim().takeIf { it.isNotEmpty() },
        descriptors = if (details.includeDescriptors) visibleDescriptors(rubric, scale) else persistentListOf(),
        deletedScaleLevels = persistentListOf(),
    )

    private fun visibleDescriptors(rubric: Rubric, scale: GradeScale): PersistentList<Descriptor> {
        val levelKeys = when (val levelMode = rubric.levelMode) {
            LevelMode.OnePerGrade -> scale.grades.map { it.uuid }
            is LevelMode.Custom -> levelMode.levels.map { it.id }
        }.toSet()
        return rubric.descriptors
            .filter { it.criterionId in rubric.leafCriterionIds && it.levelKey in levelKeys && it.text.isNotBlank() }
            .toPersistentList()
    }

    private fun blockerOf(problem: ShareProblem?, content: SharedContent): ShareBlocker =
        if (problem == ShareProblem.Scale && content.scale.grades.isEmpty()) ShareBlocker.NoGrades else ShareBlocker.Damaged
}
