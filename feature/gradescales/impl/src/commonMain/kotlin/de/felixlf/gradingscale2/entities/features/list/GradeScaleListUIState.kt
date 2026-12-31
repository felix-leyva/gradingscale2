package de.felixlf.gradingscale2.entities.features.list

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Stable
internal data class GradeScaleListUIState(
    val selectedGradeScale: GradeScale?,
    val gradeScalesNamesWithId: ImmutableList<GradeScaleNameWithId>,
    /** The list of scales has not arrived yet, so an empty one says nothing. */
    val isLoading: Boolean = false,
    /** Set if the selected scale is a copy of a share. */
    val importedFrom: ImportedItem? = null,
    /** For the points a grade needs. The percentage is a threshold and does not follow it. */
    val rounding: ResultRounding = CalculationStrategies.defaultRounding,
) {
    /** Lasts until the teacher creates or imports a scale: deleted built-in scales do not come back. */
    val hasNoGradeScales: Boolean = !isLoading && gradeScalesNamesWithId.isEmpty()
    val hasSelectedGradeScale: Boolean = selectedGradeScale != null
    val selectedGradeScaleId: String? = selectedGradeScale?.id
    val selectedGradeScaleName: String = selectedGradeScale?.gradeScaleName ?: ""

    val totalPoints: Double = selectedGradeScale?.totalPoints ?: 10.0
    val totalPointsString: String = selectedGradeScale?.totalPoints?.stringWithDecimals() ?: ""

    val gradeScaleItems: ImmutableList<GradeScaleNameAndId> =
        gradeScalesNamesWithId.map {
            GradeScaleNameAndId(name = it.gradeScaleName, id = it.gradeScaleId)
        }.toImmutableList()

    val gradeItems: ImmutableList<GradeListItemUIState> =
        selectedGradeScale?.let { scale ->
            scale.sortedPointedGrades.map { pointedGrade ->
                GradeListItemUIState(
                    uuid = pointedGrade.uuid,
                    namedGrade = pointedGrade.namedGrade,
                    percentage = pointedGrade.percentage,
                    percentageFormatted = "${(pointedGrade.percentage * 100).stringWithDecimals()} %",
                    points = pointedGrade.points,
                    pointsFormatted = rounding.neededPointsText(pointedGrade.points, scale.totalPoints, scale),
                )
            }
        }?.toImmutableList() ?: persistentListOf()

    val isEmpty: Boolean = gradeItems.isEmpty()
    val gradeCount: Int = gradeItems.size

    data class GradeScaleNameWithId(
        val gradeScaleName: String,
        val gradeScaleId: String,
    )

    @Stable
    data class GradeListItemUIState(
        val uuid: String,
        val namedGrade: String,
        val percentage: Double,
        val percentageFormatted: String,
        val points: Double,
        val pointsFormatted: String,
    ) {
        val percentageProgress: Float = percentage.toFloat().coerceIn(0f, 1f)
    }
}
