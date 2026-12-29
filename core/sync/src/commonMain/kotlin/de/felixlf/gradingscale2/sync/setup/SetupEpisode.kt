package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.channels.Channel

/** The time for which one [signIn] holds. */
internal class SetupEpisode(val signIn: SetupSignIn) {
    /** How an answer left the question, for whoever waits for it. */
    val answered = Channel<SyncSetupState>(Channel.CONFLATED)
}
