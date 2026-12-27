package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale

/**
 * Which of the teacher's scales a shared one is. "The same" means the same total and the same grades in the same best-first
 * order, so that a reused scale never grades differently from what the preview showed. An edited scale is not the same.
 */
object SharedScaleMatch {
    private val builtInId = Regex("builtin-[0-9]+")

    /** The scale a rubric of this share can use, or null if it needs its own copy. */
    fun reusableScale(content: SharedContent.RubricWithScale, shareId: ShareId, own: OwnScales): GradeScale? {
        val shared = content.scale
        val source = (content.scaleShareId ?: shareId).value
        val alike = own.scales.filter { it.gradesLike(shared) }
        return alike.firstOrNull { own.sourceShareIds[it.id] == source }
            ?: alike.firstOrNull { it.gradeScaleName == shared.gradeScaleName }
            ?: alike.firstOrNull { builtInId.matches(it.id) }
    }

    /** The teacher's own scale which has the name and the grades of [shared]: importing it would only add a twin. */
    fun identicalScale(shared: GradeScale, own: OwnScales): GradeScale? =
        own.scales.firstOrNull { it.gradeScaleName == shared.gradeScaleName && it.gradesLike(shared) }

    private fun GradeScale.gradesLike(other: GradeScale): Boolean =
        totalPoints == other.totalPoints && gradeLines() == other.gradeLines()

    private fun GradeScale.gradeLines(): List<GradeLine> = sortedGrades.map { GradeLine(it.namedGrade, it.percentage) }

    private data class GradeLine(val name: String, val percentage: Double)
}
