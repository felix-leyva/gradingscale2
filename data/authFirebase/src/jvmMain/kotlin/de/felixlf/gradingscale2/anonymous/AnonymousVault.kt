package de.felixlf.gradingscale2.anonymous

import arrow.core.Either
import de.felixlf.gradingscale2.secrets.SecretStore
import de.felixlf.gradingscale2.secrets.SecretStoreError
import io.github.aakira.napier.Napier
import kotlinx.serialization.json.Json

/** The stored anonymous identity. Blocking: file and keychain. */
internal class AnonymousVault(private val store: SecretStore) {
    /**
     * Null when there is nothing usable. A file which cannot be opened now (locked keychain) stays as it is,
     * because the store refuses to write over it.
     */
    fun read(): StoredAnonymousSession? = store.read(ENTRY).getOrNull()?.let(::decode)

    fun save(session: StoredAnonymousSession) {
        store.write(ENTRY, Json.encodeToString(StoredAnonymousSession.serializer(), session)).onLeft(::report)
    }

    fun remove() {
        store.remove(ENTRY).onLeft(::report)
    }

    private fun decode(text: String): StoredAnonymousSession? =
        Either.catch { Json.decodeFromString(StoredAnonymousSession.serializer(), text) }.getOrNull()

    /** Only the type: messages could quote what was being stored. */
    private fun report(error: SecretStoreError) {
        Napier.w("Anonymous session not stored: ${error::class.simpleName}")
    }

    private companion object {
        const val ENTRY = "anonymous"
    }
}
