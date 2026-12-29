package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.network.sync.SYNC_CONNECT_TIMEOUT_MS
import de.felixlf.gradingscale2.network.sync.syncEngineClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout

/** No auth plugin, no logging (the URL carries the token) and no silent resend of a `PATCH`. */
private val sharedHttpClient by lazy {
    syncEngineClient { install(HttpTimeout) { connectTimeoutMillis = SYNC_CONNECT_TIMEOUT_MS } }
}

/**
 * The shared catalogue over the Realtime Database REST interface. [databaseUrl] is the root of the database; query
 * parameters in it (`?ns=` for the emulator) are kept. Keep one instance: it remembers its last publish to explain a
 * refusal. The app's instance is the one bound in `networkModule`.
 */
fun rtdbSharedCatalog(databaseUrl: String, accounts: AccountService, anonymous: AuthTokenProvider): SharedCatalog =
    RtdbSharedCatalog(sharedHttpClient, databaseUrl, accounts, anonymous)

/** The shares of an account that is deleted, over the same interface. It gets no anonymous session at all. */
internal fun rtdbAccountShares(databaseUrl: String, accounts: AccountService): AccountShares =
    rtdbAccountShares(sharedHttpClient, databaseUrl, accounts)

/** What was shared without an account, over the same interface; [accounts] is never asked for a token. */
internal fun rtdbAnonymousShares(databaseUrl: String, accounts: AccountService, anonymous: AuthTokenProvider): AnonymousShares =
    rtdbAnonymousShares(sharedHttpClient, databaseUrl, accounts, anonymous)

/** For tests, which bring their own [client]. */
internal fun rtdbAnonymousShares(
    client: HttpClient,
    databaseUrl: String,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): AnonymousShares {
    val urls = RtdbSharedUrls(databaseUrl)
    val connection = SharedConnection(SharedRest(client), urls, SharingIdentities(accounts, anonymous))
    return RtdbAnonymousShares(connection, urls, AnonymousLines(connection, urls))
}

/** For tests, which bring their own [client]. */
internal fun rtdbAccountShares(client: HttpClient, databaseUrl: String, accounts: AccountService): AccountShares {
    val urls = RtdbSharedUrls(databaseUrl)
    val connection = SharedConnection(SharedRest(client), urls, SharingIdentities(accounts, NoAnonymousSession))
    return RtdbAccountShares(connection, urls, SharedRemoval(connection, urls), SharerCodes(connection, urls))
}
