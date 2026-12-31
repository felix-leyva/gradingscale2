package de.felixlf.gradingscale2.account

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PendingGoogleAnswerTest {
    private val sut = PendingGoogleAnswer()

    private fun token(state: String) = GoogleAnswer.Token(state, "a.b.c")

    @Test
    fun only_the_state_of_the_attempt_is_an_answer() {
        val answer = sut.begin("app.1")
        val right = token("app.1")

        listOf("app.2", "", "app.", "app.11", "APP.1").forEach { assertFalse(sut.offer(token(it)), it) }
        assertFalse(answer.isCompleted)

        assertTrue(sut.offer(right))
        assertSame(right, answer.getCompleted(), "also when nobody awaited it yet")
    }

    @Test
    fun an_answer_counts_once_and_only_while_somebody_waits() {
        assertFalse(sut.offer(token("app.1")), "before any attempt")
        val answer = sut.begin("app.1")
        val first = token("app.1")
        assertTrue(sut.offer(first))

        assertFalse(sut.offer(token("app.1")))

        assertSame(first, answer.getCompleted())
    }

    @Test
    fun whoever_is_first_ends_the_attempt() {
        val answered = sut.begin("app.1")
        val token = token("app.1").also(sut::offer)
        sut.cancel("app.1")
        assertSame(token, answered.getCompleted(), "the return without an answer comes later")

        val left = sut.begin("app.2")
        sut.cancel("app.2")
        assertFalse(sut.offer(token("app.2")))
        assertIs<GoogleAnswer.Cancelled>(left.getCompleted())
    }

    @Test
    fun a_new_attempt_ends_the_old_one_and_is_not_ended_by_it() {
        val old = sut.begin("app.1")
        val new = sut.begin("app.2")

        assertIs<GoogleAnswer.Cancelled>(old.getCompleted())
        sut.cancel("app.1")
        assertFalse(sut.offer(token("app.1")))
        assertFalse(new.isCompleted)
        assertTrue(sut.offer(token("app.2")))
        assertEquals("app.2", new.getCompleted().state)
    }
}
