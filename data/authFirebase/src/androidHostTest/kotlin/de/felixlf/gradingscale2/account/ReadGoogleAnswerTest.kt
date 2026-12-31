package de.felixlf.gradingscale2.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReadGoogleAnswerTest {
    private val distractors = arrayOf<Pair<String, String?>>("authuser" to "0", "error_description" to "x")

    /** State, token and error of the answer in an intent with these extras; null without one. */
    private fun read(vararg extras: Pair<String, String?>): List<String?>? =
        partsOf(readGoogleAnswer(mapOf(*distractors, *extras)::get))

    private fun partsOf(answer: GoogleAnswer?): List<String?>? = answer?.let {
        listOf(it.state, (it as? GoogleAnswer.Token)?.idToken, (it as? GoogleAnswer.Refused)?.error)
    }

    @Test
    fun reads_the_token_or_the_error_with_its_state() {
        assertEquals(listOf("app.s", "a.b.c", null), read("state" to "app.s", "id_token" to "a.b.c"))
        assertEquals(listOf("app.s", null, "access_denied"), read("state" to "app.s", "error" to "access_denied"))
    }

    @Test
    fun an_error_wins_over_a_token_unless_it_is_empty() {
        val token = "id_token" to "a.b.c"

        assertEquals(listOf("app.s", null, "access_denied"), read("state" to "app.s", token, "error" to "access_denied"))
        assertEquals(listOf("app.s", "a.b.c", null), read("state" to "app.s", token, "error" to ""))
    }

    @Test
    fun without_a_state_or_a_result_there_is_no_answer() {
        assertNull(read())
        assertNull(read("id_token" to "a.b.c"))
        assertNull(read("error" to "access_denied"))
        assertNull(read("state" to "", "id_token" to "a.b.c"))
        assertNull(read("state" to "", "error" to "access_denied"))
        assertNull(read("state" to "app.s"))
        assertNull(read("state" to "app.s", "id_token" to ""))
    }

    /** Android has decoded them already. */
    @Test
    fun values_are_taken_as_they_are() {
        assertEquals(listOf("app.%3B", "a%26b+c;", null), read("state" to "app.%3B", "id_token" to "a%26b+c;"))
        assertEquals(listOf("app.%zz", null, "x+y%"), read("state" to "app.%zz", "error" to "x+y%"))
    }

    /** As Android does when any app sends an extra of a class which this app does not have. */
    @Test
    fun an_extra_which_cannot_be_read_is_no_answer() {
        val answer = mapOf("state" to "app.s", "id_token" to "a.b.c")

        listOf("state", "error", "id_token").forEach { unreadable ->
            assertNull(readGoogleAnswer { if (it == unreadable) error("BadParcelable") else answer[it] }, unreadable)
        }
    }
}
