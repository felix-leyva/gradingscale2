package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import kotlinx.collections.immutable.ImmutableList

/**
 * [chosenGrade] is null until the setting is read: then no option is selected, instead of a wrong one for a moment. The
 * example is a grade from [exampleStart] percent, the next one starts at [exampleNext] percent.
 */
internal data class SettingsUIState(
    val chosenGrade: ChosenGradePercentage?,
    val exampleStart: String,
    val exampleNext: String,
    val options: ImmutableList<ChosenGradeOption>,
)
