package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/** How an attempt to take the data over ended. Only [Done] has written. */
internal sealed interface TakeOverResult {
    data class Done(val changedScales: Boolean) : TakeOverResult

    data class Ask(val question: SyncSetupQuestion) : TakeOverResult

    /** The sign-in, the owner or a deletion does not allow it any more. */
    data object Refused : TakeOverResult

    data class Failed(val obstacle: SetupObstacle) : TakeOverResult
}
