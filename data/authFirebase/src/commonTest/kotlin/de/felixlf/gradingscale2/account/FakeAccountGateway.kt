package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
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
        var provider: AccountProvider = AccountProvider.Password,
    )

    private val server = mutableMapOf<String, ServerAccount>()
    private val events = MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 64)

    override var currentUser: SdkUser? = null
        private set

    override val changes: Flow<Unit> = events

    var isOffline = false

    /** Every server call answers this code until cleared. */
    var failure: String? = null

    /** The address that comes with [failure]. */
    var failureEmail: String? = null

    /** Whom the teacher chooses in Google's dialog. */
    var googleAddress = "google@school.org"

    /** Like the SDKs which forget the user before they report why. */
    var dropsUserOnFailure = false
    var failsToSignOut = false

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
        account.provider = AccountProvider.Google
    }

    override suspend fun signInWithGoogle(): Either<SdkFailure, Unit> = serverCall("google") {
        addGoogle(googleAddress)
        switchUser(googleAddress).right()
    }

    override suspend fun sendConfirmationEmail(): Either<SdkFailure, Unit> = serverCall("confirmation") { Unit.right() }

    override suspend fun reload(): Either<SdkFailure, Unit> = serverCall("reload") {
        currentUser = currentUser?.email?.let(::userOf)
        Unit.right()
    }

    override suspend fun idToken(forceRefresh: Boolean): Either<SdkFailure, String> {
        val uid = currentUser?.uid ?: return SdkFailure(SdkFailureCodes.NO_USER).left()
        return serverCall("token $forceRefresh") {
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
        // Decided when the request leaves, so a test can clear it while the answer is held back
        val code = if (isOffline) "network-request-failed" else failure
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

    private fun userOf(email: String): SdkUser = server.getValue(email).let { SdkUser(it.uid, email, it.isConfirmed, it.provider) }
}
