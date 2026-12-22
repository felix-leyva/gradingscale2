package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList

/**
 * Drops a chosen class that disappears from the offered ones (archived or deleted elsewhere) while the form is open, so
 * "Start grading" is disabled instead of failing. Apply it only to loaded options: the empty list of a loading screen
 * would clear a restored choice.
 */
internal object SelectedClassRule {
    fun next(current: SelectedClass, options: ImmutableList<EvaluationClassOption>): SelectedClass = when {
        options.any { it.classId == current.classId } -> current.copy(wasSeen = true)
        current.wasSeen -> SelectedClass()
        else -> current
    }
}
