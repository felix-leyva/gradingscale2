package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.secrets.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlin.time.Clock

internal fun testAccountService(server: FakeAuthServer, store: SecretStore, clock: Clock = FakeClock()) = RestAccountService(
    api = AuthRestApi(server.engine, apiKey = "test-api-key", language = "de"),
    vault = AccountVault(store),
    clock = clock,
    io = Dispatchers.IO,
)
