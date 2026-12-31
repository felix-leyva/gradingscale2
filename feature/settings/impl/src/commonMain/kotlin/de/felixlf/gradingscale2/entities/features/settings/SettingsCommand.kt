package de.felixlf.gradingscale2.entities.features.settings

import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals

internal sealed interface SettingsCommand {
    data class ChooseGradePercentage(val option: ChosenGradePercentage) : SettingsCommand

    data class ChooseDecimals(val option: ShownDecimals) : SettingsCommand
}
