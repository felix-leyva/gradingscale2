package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage

/** [exampleText] is the percentage of [ChosenGradeExample] with this option, without a percent sign. */
internal data class ChosenGradeOption(
    val option: ChosenGradePercentage,
    val exampleText: String,
    val isSelected: Boolean,
)
