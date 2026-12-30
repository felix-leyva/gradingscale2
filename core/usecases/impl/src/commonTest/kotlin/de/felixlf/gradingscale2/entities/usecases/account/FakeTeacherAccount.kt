package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * One start of the app with the session that [storage] restores. Like the real services it forgets the stored sign-in before it
 * asks the server to delete the account, so a stop in that call looks like a sign-out.
 */
internal class FakeTeacherAccount(
    private val storage: Storage,
    private val logins: MutableSet<String>,
    private val interruption: Interruption,
    private val calls: MutableList<String>,
) : AccountService by FakeAccountService.signedIn("unused") {
    class Storage(var uid: String?)

    override val session = MutableStateFlow(storage.uid?.let(::signedIn) ?: AccountSession.SignedOut)
    var confirmError: ConfirmSignInError? = null
    var deleteError: DeleteAccountError? = null
    var signOutError: AccountError? = null

    /** What happens while the session is being deleted. */
    var whileSigningOut: suspend () -> Unit = {}

    /** What happens to the session while the teacher confirms the sign-in. */
    var whileConfirming: () -> Unit = {}

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> {
        val uid = session.value.signedInUid ?: return AccountError.NotSignedIn.left()
        return AccountIdToken(uid, unsignedIdToken(uid, "password", emailVerified = false)).right()
    }

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> {
        calls += "confirm"
        whileConfirming()
        return interruption.step(ConfirmSignInError.Failed(AccountError.Offline).left()) { confirmError?.left() ?: Unit.right() }
    }

    override suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> {
        calls += "deleteAccount"
        check(session.value.signedInUid == uid)
        storage.uid = null
        val result = interruption.step(DeleteAccountError.Unclear(AccountError.Offline).left()) {
            deleteError?.left() ?: Unit.right().also { logins -= uid }
        }
        if (result.isRight()) session.value = AccountSession.SignedOut else storage.uid = uid
        return result
    }

    /** What the server says instead of the truth. */
    var loginAnswer: LoginState? = null

    /** What happens on this device while the server is asked about the login. */
    var whileAskingAboutLogin: suspend () -> Unit = {}

    override suspend fun loginState(uid: String): LoginState {
        calls += "login $uid"
        whileAskingAboutLogin()
        return loginAnswer ?: if (uid in logins) LoginState.Exists else LoginState.Gone
    }

    override suspend fun signOut(): Either<AccountError, Unit> {
        calls += "signOut"
        whileSigningOut()
        signOutError?.let { return it.left() }
        storage.uid = null
        session.value = AccountSession.SignedOut
        return Unit.right()
    }

    companion object {
        fun accountOf(uid: String) = Account(uid, "$uid@school.org", AccountProvider.Password, isEmailConfirmed = false)

        fun signedIn(uid: String): AccountSession = AccountSession.SignedIn(accountOf(uid), survivesRestart = true)
    }
}
