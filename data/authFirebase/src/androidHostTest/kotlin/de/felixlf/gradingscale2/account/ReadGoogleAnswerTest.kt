package de.felixlf.gradingscale2.account

import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadGoogleAnswerTest {
    /** State, token and error, as the shared cases name them. */
    private fun partsOf(answer: GoogleAnswer?): List<String?>? = answer?.let {
        listOf(it.state, (it as? GoogleAnswer.Token)?.idToken, (it as? GoogleAnswer.Refused)?.error)
    }

    @Test
    fun reads_an_answer_only_with_a_state_and_a_token_or_an_error() {
        GoogleAnswerCases.answers.forEach { case ->
            val expected = (case["answer"] as? JsonObject)?.let {
                listOf(
                    it.text("state"),
                    it.textOrNull("idToken"),
                    it.textOrNull("error"),
                )
            }

            assertEquals(expected, partsOf(readGoogleAnswer(case.text("fragment"))), case.text("what"))
        }
    }

    @Test
    fun reads_what_the_return_page_has_encoded() {
        assertEquals(listOf("app.;#", "a&b", null), partsOf(readGoogleAnswer("state=app.%3B%23&id_token=a%26b")))
        assertEquals(listOf("app.s", null, "x y"), partsOf(readGoogleAnswer("state=app.s&error=x+y")))
    }

    /** Any app can call the Activity with any address. */
    @Test
    fun an_address_which_nobody_encoded_is_no_answer() {
        listOf("state=%&id_token=a.b.c", "state=app.s&id_token=%zz", "state&id_token", "&&=", "=app.s").forEach {
            assertNull(readGoogleAnswer(it), it)
        }
    }
}
