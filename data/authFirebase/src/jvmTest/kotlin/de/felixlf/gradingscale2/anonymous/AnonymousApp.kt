package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.account.AuthRestApi
import de.felixlf.gradingscale2.account.FakeAuthServer
import de.felixlf.gradingscale2.account.FakeClock
import de.felixlf.gradingscale2.secrets.SecretStore
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withTimeout
import kotlin.time.Clock

/** One run of the desktop app, wired as in the DI module. */
internal class AnonymousApp(
    server: FakeAuthServer,
    store: SecretStore,
    clock: Clock = FakeClock(),
) {
    val vault = AnonymousVault(store)
    val auth = RestAnonymousAuth(AuthRestApi(server.engine, apiKey = "test-api-key", language = "de"), vault, clock, Dispatchers.IO)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val provider = RestAuthTokenProvider(auth, scope) { Napier.w(it) }

    val token: String? get() = provider.getTokenFlow().value

    /** Waits for the sign-ins and fetches the provider started on its own. */
    suspend fun settle() = withTimeout(10_000) {
        while (scope.coroutineContext.job.children.any()) scope.coroutineContext.job.children.toList().joinAll()
    }

    suspend fun firstToken(): String = withTimeout(10_000) { checkNotNull(provider.getTokenFlow().first { it != null }) }
        .also { settle() }
}
