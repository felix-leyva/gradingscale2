package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator

/**
 * The values a row may hold, checked the same way before writing and after reading: what the domain models refuse
 * must never reach another device. NaN and infinity fail the ranges too.
 */
internal object SyncItemValidator {
    private val fraction = 0.0..1.0

    fun isValid(item: SyncItem): Boolean = when (item) {
        is SyncItem.GradeScale -> item.totalPoints.isFinite() && item.totalPoints > 0.0
        is SyncItem.Grade -> item.percentage in fraction
        is SyncItem.Rubric -> RubricStructureValidator.isValid(item.rubric)
        is SyncItem.CriterionGrade -> item.exactPercent == null || item.exactPercent in fraction
        is SyncItem.SchoolClass,
        is SyncItem.Student,
        is SyncItem.ClassMember,
        is SyncItem.Evaluation,
        is SyncItem.RosterRow,
        -> true
    }
}
