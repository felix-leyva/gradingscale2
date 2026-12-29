package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import kotlinx.collections.immutable.ImmutableList

/** What the grades of one rubric have in common, which decides the sentences around their cards. */
internal class SetAsideSummary(grades: ImmutableList<SetAsideGrade>) {
    val hasOneCriterion: Boolean = grades.map { it.grade.criterionId }.distinct().size == 1

    /** Of the only criterion; null if there are several, or if nobody knows its name. A blank name is none. */
    val criterionName: String? =
        grades.firstNotNullOfOrNull { it.criterionName?.takeUnless(String::isBlank) }.takeIf { hasOneCriterion }

    /** Else one pupil could stand there twice without a difference. */
    val namesEvaluations: Boolean = grades.map { it.grade.evaluationId }.distinct().size > 1
}
