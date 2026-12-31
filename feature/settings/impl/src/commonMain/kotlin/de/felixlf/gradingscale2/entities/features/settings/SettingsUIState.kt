package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.ImmutableList

/**
 * [chosenGrade] and [decimals] are null until the settings are read: then no option is selected, instead of a wrong one for
 * a moment. The example of the options is a grade from [exampleStart] percent, the next one starts at [exampleNext] percent.
 */
internal data class SettingsUIState(
    val chosenGrade: ChosenGradePercentage?,
    val exampleStart: String,
    val exampleNext: String,
    val options: ImmutableList<ChosenGradeOption>,
    val decimals: ShownDecimals?,
    val roundingExample: RoundingExample,
)
