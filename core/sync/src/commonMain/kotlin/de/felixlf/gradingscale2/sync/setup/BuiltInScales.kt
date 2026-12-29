package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Tells the shipped scales that nobody touched from the teacher's own. One of an older shipped list counts as changed,
 * which only leads to a question.
 */
internal class BuiltInScales(shipped: ImmutableList<GradeScale>) {
    private val contents: Map<String, ScaleContent> = shipped.associate { scale ->
        val grades = scale.grades.map { GradeContent(it.uuid, it.namedGrade, it.percentage) }.toImmutableSet()
        scale.id to ScaleContent(scale.gradeScaleName, scale.totalPoints, sourceShareId = null, grades = grades)
    }

    /** The place in the list is not compared: it differs between installs. */
    fun isUntouched(unit: ScaleUnit): Boolean = contents[unit.id] == unit.content()
}
