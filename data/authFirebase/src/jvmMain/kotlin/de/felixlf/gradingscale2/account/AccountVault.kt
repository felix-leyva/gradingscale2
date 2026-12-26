package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.secrets.SecretStore
import de.felixlf.gradingscale2.secrets.SecretStoreError
import kotlinx.serialization.json.Json

/** The stored account. Blocking: file and keychain. */
internal class AccountVault(private val store: SecretStore) {
    /**
     * Right(null) = there is no account file. Left = there is one which gives no account now (locked, lost key or
     * damaged): that is not "signed out", and the file is left as it is.
     */
    fun read(): Either<SecretStoreError, StoredAccount?> = either {
        val text = store.read(ENTRY).bind()
        if (text == null) {
            ensure(!store.hasFile()) { SecretStoreError.ProtectionUnavailable }
            null
        } else {
            decode(text).bind()
        }
    }

    fun save(account: StoredAccount): Either<SecretStoreError, Unit> =
        store.write(ENTRY, Json.encodeToString(StoredAccount.serializer(), account))

    fun erase(): Either<SecretStoreError, Unit> = store.erase()

    /** Checked before an update, so it cannot bring back a deleted account file. */
    fun hasFile(): Boolean = store.hasFile()

    private fun decode(text: String): Either<SecretStoreError, StoredAccount> =
        Either.catch { Json.decodeFromString(StoredAccount.serializer(), text) }
            .mapLeft { SecretStoreError.ProtectionUnavailable }

    private companion object {
        const val ENTRY = "account"
    }
}
