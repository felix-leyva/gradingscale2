package de.felixlf.gradingscale2.account

import java.net.URI
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GoogleRequestTest {
    @Test
    fun asks_for_the_email_and_nothing_else() {
        val returnAddress = "http://localhost:8099/google-return.html"
        val attempt = GoogleAttempt(state = "app.s", rawNonce = GoogleAnswerCases.rawNonce)

        val address = URI(googleRequest(GoogleAnswerCases.clientId, returnAddress, attempt))

        assertEquals("https://accounts.google.com/o/oauth2/v2/auth", address.toString().substringBefore('?'))
        val parameters = address.rawQuery.split('&').map { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        assertEquals(
            listOf(
                "client_id" to GoogleAnswerCases.clientId,
                "redirect_uri" to returnAddress,
                "response_type" to "id_token",
                "scope" to "openid email",
                "state" to "app.s",
                "nonce" to GoogleAnswerCases.nonceHash,
                "prompt" to "select_account",
            ),
            parameters,
        )
        assertTrue("&redirect_uri=http%3A%2F%2Flocalhost%3A8099%2Fgoogle-return.html&" in address.toString())
    }
}
