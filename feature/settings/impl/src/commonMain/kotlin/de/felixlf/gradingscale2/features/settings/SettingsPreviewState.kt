package de.felixlf.gradingscale2.features.settings

import de.felixlf.gradingscale2.entities.features.settings.ChosenGradeOption
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIState
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import kotlinx.collections.immutable.persistentListOf

/** For previews and renders. */
internal fun settingsPreviewState(chosenGrade: ChosenGradePercentage? = ChosenGradePercentage.Lowest) = SettingsUIState(
    chosenGrade = chosenGrade,
    exampleStart = "81",
    exampleNext = "92",
    options = persistentListOf(
        previewOption(ChosenGradePercentage.Lowest, "81", chosenGrade),
        previewOption(ChosenGradePercentage.Middle, "86", chosenGrade),
        previewOption(ChosenGradePercentage.Highest, "91.99", chosenGrade),
    ),
)

private fun previewOption(option: ChosenGradePercentage, exampleText: String, chosenGrade: ChosenGradePercentage?) =
    ChosenGradeOption(option, exampleText, isSelected = option == chosenGrade)
