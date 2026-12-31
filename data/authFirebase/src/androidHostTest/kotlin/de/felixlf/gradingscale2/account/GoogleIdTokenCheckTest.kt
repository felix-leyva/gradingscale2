package de.felixlf.gradingscale2.account

import arrow.core.left
import arrow.core.right
import kotlin.test.Test
import kotlin.test.assertEquals

class GoogleIdTokenCheckTest {
    private val cases = GoogleAnswerCases
    private val refused = SdkFailure("google-token-refused").left()

    private fun checked(token: String) = checkedIdToken(token, cases.clientId, cases.nonceHash)

    @Test
    fun takes_only_a_token_of_this_attempt_which_names_nobody() {
        assertEquals(setOf("true", "false"), cases.tokens.map { it.text("isAccepted") }.toSet())
        cases.tokens.forEach { case ->
            val token = cases.tokenWith(case.getValue("claims"))

            assertEquals(if (case.text("isAccepted") == "true") token.right() else refused, checked(token), case.text("what"))
        }
    }

    @Test
    fun takes_no_token_which_it_cannot_read() {
        cases.unreadableTokens.forEach { assertEquals(refused, checked(it.text("token")), it.text("what")) }
    }
}
