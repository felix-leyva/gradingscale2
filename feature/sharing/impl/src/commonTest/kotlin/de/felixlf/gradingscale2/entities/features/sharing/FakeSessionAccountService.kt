package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.flow.MutableStateFlow

/** Sharing only reads the session. */
internal class FakeSessionAccountService : AccountService {
    override val session = MutableStateFlow<AccountSession>(AccountSession.SignedOut)

    override suspend fun createAccount(email: String, password: String) = error("Not used")

    override suspend fun signIn(email: String, password: String) = error("Not used")

    override suspend fun sendConfirmationEmail() = error("Not used")

    override suspend fun reload() = error("Not used")

    override suspend fun sendPasswordReset(email: String) = error("Not used")

    override suspend fun signOut() = error("Not used")

    override suspend fun idToken(forceRefresh: Boolean) = error("Not used")
}
