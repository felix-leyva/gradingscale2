package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.network.sync.SYNC_CONNECT_TIMEOUT_MS
import de.felixlf.gradingscale2.network.sync.syncEngineClient
import io.ktor.client.plugins.HttpTimeout

/** No auth plugin, no logging (the URL carries the token) and no silent resend of a `PATCH`. */
private val sharedHttpClient by lazy {
    syncEngineClient { install(HttpTimeout) { connectTimeoutMillis = SYNC_CONNECT_TIMEOUT_MS } }
}

/**
 * The shared catalogue over the Realtime Database REST interface. [databaseUrl] is the root of the database; query
 * parameters in it (`?ns=` for the emulator) are kept. Keep one instance: it remembers its last publish to explain a
 * refusal. Not bound in Koin yet: the database it needs is not configured before #115.
 */
fun rtdbSharedCatalog(databaseUrl: String, accounts: AccountService, anonymous: AuthTokenProvider): SharedCatalog =
    RtdbSharedCatalog(sharedHttpClient, databaseUrl, accounts, anonymous)
