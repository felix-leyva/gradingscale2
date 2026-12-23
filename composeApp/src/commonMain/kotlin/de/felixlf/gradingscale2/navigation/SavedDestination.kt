package de.felixlf.gradingscale2.navigation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How [Destinations] is stored. Android's saved state keeps an enum as its position, so this order is the one of the
 * first release and must never change; new entries go to the end. The serial name is the one stored before this type
 * existed.
 */
@Serializable
@SerialName("de.felixlf.gradingscale2.navigation.Destinations")
internal enum class SavedDestination(val destination: Destinations) {
    GradeScaleList(Destinations.GradeScaleList),
    GradeScaleCalculator(Destinations.GradeScaleCalculator),
    WeightedGradeCalculator(Destinations.WeightedGradeCalculator),
    GradeImporter(Destinations.GradeImporter),
    Rubrics(Destinations.Rubrics),
    Classes(Destinations.Classes),
}
