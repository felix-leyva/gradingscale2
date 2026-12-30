package de.felixlf.gradingscale2.entities.features.sharing

internal sealed interface SharingRulesCommand {
    data object Accept : SharingRulesCommand
}
