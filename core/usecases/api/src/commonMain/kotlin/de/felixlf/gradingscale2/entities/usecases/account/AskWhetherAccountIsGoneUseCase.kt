package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.network.LoginState

/**
 * Asks the server whether the account of the session still exists. With [LoginState.Gone] the question about the data on this
 * device is stored and the sign-out was tried, so the caller only has to ask it; without data of this account the answer is
 * [LoginState.Unclear], as there is nothing to ask. [LoginState.Exists] takes back a stored question that was wrong. Removes no
 * data.
 */
fun interface AskWhetherAccountIsGoneUseCase {
    suspend operator fun invoke(): LoginState
}
