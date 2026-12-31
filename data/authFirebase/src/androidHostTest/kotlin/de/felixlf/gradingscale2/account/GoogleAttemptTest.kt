package de.felixlf.gradingscale2.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GoogleAttemptTest {
    @Test
    fun hashes_the_nonce_as_firebase_does() {
        assertEquals(GoogleAnswerCases.nonceHash, GoogleAttempt(rawNonce = GoogleAnswerCases.rawNonce).nonceHash)
    }

    @Test
    fun every_attempt_has_a_state_and_a_nonce_of_its_own() {
        val attempts = List(20) { GoogleAttempt() }

        // 32 bytes each
        attempts.forEach {
            assertTrue(Regex("app\\.[A-Za-z0-9_-]{43}").matches(it.state), "state")
            assertTrue(Regex("[A-Za-z0-9_-]{43}").matches(it.rawNonce), "nonce")
        }
        assertEquals(40, attempts.flatMap { listOf(it.state.removePrefix("app."), it.rawNonce) }.toSet().size)
    }
}
