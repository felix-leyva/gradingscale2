package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Whether a scale with the id of a rubric's scale really is that one. In versions before #97, after all scales were
 * deleted the shipped ones were created again with their old ids but new grade ids, and such data is still stored. The
 * texts of a "one per grade" rubric belong to grade ids.
 */
object RubricScaleRule {
    /**
     * False when leaf criteria have written texts and none of their entries is on a grade of [gradeScale]. Blank entries
     * count as well: right after a change of the scale the teacher can clear every copy, while the texts are still on the
     * grades of the scale before. A scale without grades has no levels at all; EvaluationBlockerRule says so.
     */
    fun belongsTo(rubric: Rubric, gradeScale: GradeScale): Boolean {
        val leafDescriptors = rubric.descriptors.filter { it.criterionId in rubric.leafCriterionIds }
        val gradeIds = gradeScale.grades.map { it.uuid }.toSet()
        return rubric.levelMode != LevelMode.OnePerGrade ||
            gradeIds.isEmpty() ||
            leafDescriptors.none { it.text.isNotBlank() } ||
            leafDescriptors.any { it.levelKey in gradeIds }
    }
}
