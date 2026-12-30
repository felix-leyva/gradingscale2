package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.network.LoginState

/** Asks the server about the login and changes nothing here. Call it in a turn of [SdkCalls]. */
internal class SdkLoginState(
    private val gateway: AccountGateway,
    private val state: SdkAccountState,
) {
    /** A user who is still there is asked about anew; what was heard earlier counts only after the SDK has forgotten it. */
    suspend fun stateOf(uid: String): LoginState = when (state.currentUser?.uid) {
        uid -> askAbout(uid)
        null -> if (state.isKnownGone(uid)) LoginState.Gone else LoginState.Unclear
        else -> LoginState.Unclear
    }

    /** Only "no such user" is proof: every other code can also come for an account that exists. */
    private suspend fun askAbout(uid: String): LoginState = gateway.reload().fold(
        ifLeft = { if (it.code == SdkFailureCodes.USER_NOT_FOUND) LoginState.Gone else LoginState.Unclear },
        ifRight = { if (state.currentUser?.uid == uid) LoginState.Exists else LoginState.Unclear },
    )
}
