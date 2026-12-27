package de.felixlf.gradingscale2.account.browser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.KeyFactory
import java.security.KeyPair
import java.security.SecureRandom
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Suppress("ktlint:standard:function-naming")
class HandOffKeyTest {
    /** Made by the page's own `desktop-signin-request.js` under Node, with a key which exists only for this test. */
    private val vector = Json.parseToJsonElement(checkNotNull(javaClass.getResource("/desktop-hand-off-vector.json")).readText())
        .jsonObject.mapValues { it.value.jsonPrimitive.content }

    private fun vectorKey(state: String = vector.getValue("state")): HandOffKey {
        val factory = KeyFactory.getInstance("RSA")
        val decoder = Base64.getUrlDecoder()
        val keys = KeyPair(
            factory.generatePublic(X509EncodedKeySpec(decoder.decode(vector.getValue("publicKey")))),
            factory.generatePrivate(PKCS8EncodedKeySpec(decoder.decode(vector.getValue("privateKey")))),
        )
        return HandOffKey(keys, state)
    }

    private fun HandOffKey.openVector() = open(vector.getValue("wrappedKey"), vector.getValue("iv"), vector.getValue("data"))

    @Test
    fun what_the_web_page_encrypts_opens() {
        val sut = vectorKey()

        assertEquals("refresh-token-from-the-page", sut.openVector().getOrNull())
        assertEquals(vector.getValue("publicKey"), sut.publicKey)
        assertEquals(vector.getValue("code"), sut.code)
    }

    @Test
    fun data_made_for_another_state_does_not_open() {
        assertTrue(vectorKey(state = "vector-state-0123456780").openVector().isLeft())
    }

    @Test
    fun another_attempts_key_does_not_open_it() {
        assertTrue(HandOffKey.create(SecureRandom()).openVector().isLeft())
    }

    @Test
    fun only_the_exact_state_is_accepted() {
        val sut = vectorKey()
        val state = sut.state

        assertTrue(sut.isState(state))
        listOf("", state.dropLast(1), "$state-", state.uppercase()).forEach { assertFalse(sut.isState(it), it) }
    }

    @Test
    fun each_attempt_has_its_own_state_and_key() {
        val first = HandOffKey.create(SecureRandom())
        val second = HandOffKey.create(SecureRandom())

        assertNotEquals(first.state, second.state)
        assertNotEquals(first.publicKey, second.publicKey)
        assertEquals(43, first.state.length, "32 bytes")
    }

    /** The same two vectors are in `composeApp/web-tests`. */
    @Test
    fun the_code_keeps_a_leading_zero_and_reads_the_digest_without_a_sign() {
        assertEquals("02 37", handOffCode("key-15", "state"))
        assertEquals("53 98", handOffCode("key-0", "state"))
    }
}
