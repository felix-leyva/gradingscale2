package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage

internal sealed interface SettingsCommand {
    data class ChooseGradePercentage(val option: ChosenGradePercentage) : SettingsCommand
}
