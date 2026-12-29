package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget

internal sealed interface ShareCommand {
    data class Load(val target: ShareTarget) : ShareCommand

    data object AcceptRules : ShareCommand

    data class Edit(val change: (ShareDetails) -> ShareDetails) : ShareCommand

    data object Submit : ShareCommand

    /** The window is gone. */
    data object Leave : ShareCommand
}
