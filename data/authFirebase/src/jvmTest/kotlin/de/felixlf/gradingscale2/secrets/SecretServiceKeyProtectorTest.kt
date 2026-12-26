package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SecretServiceKeyProtectorTest {
    private val key = ByteArray(SESSION_KEY_BYTES) { (it + 7).toByte() }

    private class FakeSecretService(
        var secret: String? = null,
        private val accepts: Boolean = true,
        private val lookupFails: Boolean = false,
        private val exists: Either<SecretServiceError, Boolean>? = null,
    ) : SecretServiceApi {
        override fun store(secret: String): Boolean {
            if (accepts) this.secret = secret
            return accepts
        }

        override fun lookup(): Either<SecretServiceError, String?> = if (lookupFails) SecretServiceError.left() else secret.right()

        override fun search(): Either<SecretServiceError, Boolean> = exists ?: (secret != null).right()
    }

    private fun load(service: SecretServiceApi) = SecretServiceKeyProtector(service).load()

    @Test
    fun savedKeyIsFoundAgain() {
        val protector = SecretServiceKeyProtector(FakeSecretService())

        assertTrue(protector.save(key))

        assertContentEquals(key, assertIs<KeyLookup.Found>(protector.load()).key)
    }

    @Test
    fun missingOnlyWhenNeitherLookupNorSearchFindAnything() {
        assertEquals(KeyLookup.Missing, load(FakeSecretService()))
    }

    @Test
    fun lockedItemIsUnavailable() {
        assertEquals(KeyLookup.Unavailable, load(FakeSecretService(exists = true.right())))
    }

    @Test
    fun errorsAndForeignContentAreUnavailable() {
        assertEquals(KeyLookup.Unavailable, load(FakeSecretService(lookupFails = true)))
        assertEquals(KeyLookup.Unavailable, load(FakeSecretService(exists = SecretServiceError.left())))
        assertEquals(KeyLookup.Unavailable, load(FakeSecretService(secret = "not a key")))
    }

    @Test
    fun saveFailsWhenStoringFailsOrTheKeyDoesNotReadBack() {
        val previous = "00".repeat(SESSION_KEY_BYTES)
        assertFalse(SecretServiceKeyProtector(FakeSecretService(accepts = false)).save(key))
        assertFalse(SecretServiceKeyProtector(FakeSecretService(secret = previous, accepts = false)).save(key))
        val ignoring = object : SecretServiceApi by FakeSecretService() {
            override fun store(secret: String): Boolean = true
        }
        assertFalse(SecretServiceKeyProtector(ignoring).save(key))
    }
}
