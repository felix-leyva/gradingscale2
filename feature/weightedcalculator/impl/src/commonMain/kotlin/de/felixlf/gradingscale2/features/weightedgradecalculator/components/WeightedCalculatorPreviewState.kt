package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** A chosen scale with two partial grades, for the previews of the screen and its parts. */
internal fun weightedCalculatorPreviewState(
    grades: ImmutableList<WeightedGrade> = persistentListOf(
        WeightedGrade(percentage = 0.95, weight = 2.0, uuid = "1"),
        WeightedGrade(percentage = 0.80, weight = 1.0, uuid = "2"),
    ),
): WeightCalculatorUIState {
    val scale = MockGradeScalesGenerator().gradeScales.first()
    return WeightCalculatorUIState(
        gradeScaleNameAndIds = persistentListOf(GradeScaleNameAndId(id = scale.id, name = scale.gradeScaleName)),
        selectedGradeScale = scale,
        grades = grades,
        selectedGrade = null,
    )
}
