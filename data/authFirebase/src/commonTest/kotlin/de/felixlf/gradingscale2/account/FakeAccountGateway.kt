package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Stands for the SDK: its stored [currentUser] outlives a service instance, like a real one outlives the app. */
internal class FakeAccountGateway(
    restoresAtOnce: Boolean = true,
    override val canSignInWithGoogle: Boolean = false,
) : AccountGateway {
    private class ServerAccount(
        val uid: String,
        var password: String?,
        var isConfirmed: Boolean = false,
        var googleEmail: String? = null,
        var hasProfile: Boolean = false,
    )

    private val server = mutableMapOf<String, ServerAccount>()
    private val events = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 64)

    override var currentUser: SdkUser? = null
        private set

    override val changes: Flow<Unit> = events

    var isOffline = false

    /** Every server call answers this code until cleared. */
    var failure: String? = null

    /** Answers of single calls, by their name in [calls]. */
    val failures = mutableMapOf<String, String>()

    /** The address that comes with [failure]. */
    var failureEmail: String? = null

    /** Whom the teacher chooses in Google's dialog. */
    var googleAddress = "google@school.org"

    /** Whether Google's answer carries a name and a picture, which Firebase copies to the user. */
    var googleSendsProfile = false

    /** What the SDK says if the chosen Google account has no user: web and iOS "mismatch", Android "not found". */
    var unknownUserCode = "user-mismatch"

    /** The code of a wrong password. With email enumeration protection a missing account gives the same. */
    var wrongPasswordCode = "wrong-password"

    /** Runs when a request leaves, to look at what is stored just then. */
    var onRequest: (String) -> Unit = {}

    /** Like the SDKs which forget the user before they report why. */
    var dropsUserOnFailure = false
    var failsToSignOut = false

    /** False: a deletion succeeds on the server, but the SDK still has its user. */
    var dropsUserOnDelete = true

    /** While set, a server call waits here before it answers. */
    var gate: CompletableDeferred<Unit>? = null
    val calls = mutableListOf<String>()
    private var tokens = 0

    init {
        if (restoresAtOnce) restore()
    }

    fun restore() {
        events.tryEmit(Unit)
    }

    fun register(email: String, password: String, uid: String = "uid-$email") {
        server[email] = ServerAccount(uid, password)
    }

    fun openConfirmationLink(email: String) {
        server.getValue(email).isConfirmed = true
    }

    fun isRegistered(email: String) = email in server

    /** On another device, or by the owner of the project. */
    fun deleteElsewhere(email: String) {
        server -= email
    }

    /** The SDK signing out by itself. */
    fun dropUser() {
        currentUser = null
        restore()
    }

    fun switchUser(email: String) {
        currentUser = userOf(email)
        restore()
    }

    override suspend fun createUser(email: String, password: String): Either<SdkFailure, Unit> = serverCall("create $email") {
        if (email in server) return@serverCall SdkFailure("email-already-in-use").left()
        register(email, password)
        switchUser(email).right()
    }

    override suspend fun signIn(email: String, password: String): Either<SdkFailure, Unit> = serverCall("signIn $email") {
        if (server[email]?.password != password) return@serverCall SdkFailure("invalid-credential").left()
        switchUser(email).right()
    }

    /** On any device. Like the server: same uid, and a password that was never confirmed is removed. */
    fun addGoogle(email: String) {
        val account = server.getOrPut(email) { ServerAccount("uid-$email", password = null) }
        if (!account.isConfirmed) account.password = null
        account.isConfirmed = true
        account.googleEmail = email
        if (googleSendsProfile) account.hasProfile = true
    }

    /** An account from before the app removed names. */
    fun giveProfile(email: String) {
        server.getValue(email).hasProfile = true
    }

    fun hasProfile(email: String) = server.getValue(email).hasProfile

    override suspend fun signInWithGoogle(): Either<SdkFailure, Unit> = serverCall("google") {
        addGoogle(googleAddress)
        switchUser(googleAddress).right()
    }

    override suspend fun reauthenticate(password: String): Either<SdkFailure, Unit> = serverCall("reauthenticate") {
        val account = server[currentUser?.email] ?: return@serverCall SdkFailure(unknownUserCode).left()
        if (account.password == password) Unit.right() else SdkFailure(wrongPasswordCode).left()
    }

    override suspend fun reauthenticateWithGoogle(): Either<SdkFailure, Unit> = serverCall("reauthenticate google") {
        val chosen = server[googleAddress] ?: return@serverCall SdkFailure(unknownUserCode).left()
        if (chosen.uid == currentUser?.uid) Unit.right() else SdkFailure("user-mismatch").left()
    }

    override suspend fun delete(uid: String): Either<SdkFailure, Unit> {
        val email = currentUser?.takeIf { it.uid == uid }?.email ?: return SdkFailure(SdkFailureCodes.NO_USER).left()
        return serverCall("delete") {
            if (server.remove(email) == null) return@serverCall SdkFailure("user-token-expired").left()
            // An event while the user is still there, which must not bring the marker back
            restore()
            if (dropsUserOnDelete && currentUser?.email == email) dropUser()
            Unit.right()
        }
    }

    /** Like the SDKs' `updatePassword`: it replaces a password that is there. */
    override suspend fun addPassword(password: String): Either<SdkFailure, Unit> = serverCall("add password") {
        val account = currentAccount() ?: return@serverCall SdkFailure(SdkFailureCodes.NO_USER).left()
        account.password = password
        refreshUser()
    }

    override suspend fun addGoogle(): Either<SdkFailure, Unit> = serverCall("add google") {
        val account = currentAccount() ?: return@serverCall SdkFailure(SdkFailureCodes.NO_USER).left()
        if (account.googleEmail != null) return@serverCall SdkFailure("provider-already-linked").left()
        if (server.values.any { it !== account && it.googleEmail == googleAddress }) {
            return@serverCall SdkFailure("credential-already-in-use").left()
        }
        account.googleEmail = googleAddress
        if (googleSendsProfile) account.hasProfile = true
        refreshUser()
    }

    override suspend fun removeSignInMethod(provider: AccountProvider): Either<SdkFailure, Unit> = serverCall("remove $provider") {
        val account = currentAccount() ?: return@serverCall SdkFailure(SdkFailureCodes.NO_USER).left()
        when {
            provider == AccountProvider.Google && account.googleEmail != null -> account.googleEmail = null
            provider == AccountProvider.Password && account.password != null -> account.password = null
            else -> return@serverCall SdkFailure("no-such-provider").left()
        }
        refreshUser()
    }

    /** On another device. */
    fun addPasswordElsewhere(email: String, password: String) {
        server.getValue(email).password = password
    }

    /** On another device. */
    fun removeElsewhere(email: String, provider: AccountProvider) {
        val account = server.getValue(email)
        if (provider == AccountProvider.Google) account.googleEmail = null else account.password = null
    }

    private fun currentAccount(): ServerAccount? = currentUser?.email?.let(server::get)

    private fun refreshUser(): Either<SdkFailure, Unit> {
        currentUser = currentUser?.email?.let(::userOf)
        return Unit.right()
    }

    override suspend fun removeProfile(): Either<SdkFailure, Unit> = serverCall("remove profile") {
        val email = currentUser?.email ?: return@serverCall SdkFailure(SdkFailureCodes.NO_USER).left()
        server.getValue(email).hasProfile = false
        currentUser = userOf(email)
        Unit.right()
    }

    override suspend fun sendConfirmationEmail(): Either<SdkFailure, Unit> = serverCall("confirmation") { Unit.right() }

    override suspend fun reload(): Either<SdkFailure, Unit> {
        if (currentUser == null) return SdkFailure(SdkFailureCodes.NO_USER).left()
        return serverCall("reload") {
            // As the web SDK says it for an account that is gone
            if (currentUser?.email !in server) SdkFailure("user-token-expired").left() else refreshUser()
        }
    }

    override suspend fun idToken(forceRefresh: Boolean): Either<SdkFailure, String> {
        val uid = currentUser?.uid ?: return SdkFailure(SdkFailureCodes.NO_USER).left()
        return serverCall("token $forceRefresh") {
            if (forceRefresh && currentUser?.email !in server) return@serverCall SdkFailure("user-token-expired").left()
            if (forceRefresh || tokens == 0) tokens++
            "token-$uid-$tokens".right()
        }
    }

    override suspend fun sendPasswordReset(email: String): Either<SdkFailure, Unit> = serverCall("reset $email") {
        if (email in server) Unit.right() else SdkFailure("user-not-found").left()
    }

    override suspend fun signOut(): Either<SdkFailure, Unit> {
        if (failsToSignOut) return SdkFailure("keychain-error").left()
        // An event while the user is still there, which must not bring the marker back
        restore()
        dropUser()
        return Unit.right()
    }

    private suspend fun <T> serverCall(name: String, answer: () -> Either<SdkFailure, T>): Either<SdkFailure, T> {
        calls += name
        onRequest(name)
        // Decided when the request leaves, so a test can clear it while the answer is held back
        val code = if (isOffline) "network-request-failed" else failures[name] ?: failure
        val held = gate ?: return respond(code, answer)
        // Like the SDKs: the request goes on and takes effect even when nobody waits for it any more
        return CoroutineScope(Dispatchers.Unconfined).async {
            held.await()
            respond(code, answer)
        }.await()
    }

    private fun <T> respond(code: String?, answer: () -> Either<SdkFailure, T>): Either<SdkFailure, T> {
        if (code == null) return answer()
        if (dropsUserOnFailure) dropUser()
        return SdkFailureCodes.failure(code, failureEmail).left()
    }

    private fun userOf(email: String): SdkUser = server.getValue(email).let { account ->
        val methods = listOfNotNull(
            account.password?.let { SignInMethod(AccountProvider.Password, email) },
            account.googleEmail?.let { SignInMethod(AccountProvider.Google, it) },
        )
        val provider = accountProviderOf(methods.map { it.provider.providerId })
        SdkUser(account.uid, email, account.isConfirmed, provider, account.hasProfile, methods)
    }
}
