package de.felixlf.gradingscale2.features.settings

import de.felixlf.gradingscale2.entities.features.settings.ChosenGradeOption
import de.felixlf.gradingscale2.entities.features.settings.RoundingExample
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIState
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.collections.immutable.persistentListOf

/** For previews and renders. */
internal fun settingsPreviewState(
    chosenGrade: ChosenGradePercentage? = ChosenGradePercentage.Lowest,
    decimals: ShownDecimals? = ShownDecimals.Two,
) = SettingsUIState(
    chosenGrade = chosenGrade,
    exampleStart = "81",
    exampleNext = "92",
    options = persistentListOf(
        previewOption(ChosenGradePercentage.Lowest, "81", chosenGrade),
        previewOption(ChosenGradePercentage.Middle, "86", chosenGrade),
        previewOption(ChosenGradePercentage.Highest, highestText(decimals), chosenGrade),
    ),
    decimals = decimals,
    roundingExample = RoundingExample.of(CalculationSettings(decimals = decimals ?: ShownDecimals.Two)),
)

private fun highestText(decimals: ShownDecimals?) = when (decimals) {
    ShownDecimals.Whole -> "91"
    ShownDecimals.One -> "91.9"
    ShownDecimals.Two, null -> "91.99"
}

private fun previewOption(option: ChosenGradePercentage, exampleText: String, chosenGrade: ChosenGradePercentage?) =
    ChosenGradeOption(option, exampleText, isSelected = option == chosenGrade)
