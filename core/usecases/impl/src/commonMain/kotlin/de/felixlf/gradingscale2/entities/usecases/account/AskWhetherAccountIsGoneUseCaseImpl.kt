package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.LoginState
import kotlinx.coroutines.flow.first

internal class AskWhetherAccountIsGoneUseCaseImpl(
    private val accounts: AccountService,
    private val question: DeletedElsewhereQuestion,
    private val signOut: SignOutUseCase,
) : AskWhetherAccountIsGoneUseCase {
    override suspend fun invoke(): LoginState {
        val session = accounts.session.first { it !is AccountSession.Restoring }
        val uid = session.knownUid ?: return LoginState.Unclear
        return when (accounts.loginState(uid)) {
            LoginState.Gone -> storeAndSignOut(uid, session)
            LoginState.Exists -> LoginState.Exists.also { question.withdraw(uid) }
            LoginState.Unclear -> LoginState.Unclear
        }
    }

    /**
     * The question goes first: after a sign-out nobody would know of it. If the sign-out fails, the stored question still wins
     * over the session, and it is tried again. It takes the lock of the record itself, so the session can be another by then.
     */
    private suspend fun storeAndSignOut(uid: String, session: AccountSession): LoginState {
        if (!question.store(uid, session)) return LoginState.Unclear
        if (accounts.session.value.knownUid == uid) signOut()
        return LoginState.Gone
    }
}
