package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class FakeRubricSnapshot(
    val rubrics: ImmutableList<Rubric> = persistentListOf(),
    val evaluations: ImmutableList<Evaluation> = persistentListOf(),
    val grades: ImmutableList<CriterionGrade> = persistentListOf(),
)
