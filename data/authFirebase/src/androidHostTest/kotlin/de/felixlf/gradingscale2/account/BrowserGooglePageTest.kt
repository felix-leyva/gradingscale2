package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserGooglePageTest {
    private val activity = Activity()
    private val foreground = ForegroundActivity().also { it.onActivityResumed(activity) }
    private val pending = PendingGoogleAnswer()
    private val opened = mutableListOf<Pair<Activity, Map<String, String>>>()
    private var hasBrowser = true
    private val cancelled = SdkFailure("cancelled").left()

    private val sut = BrowserGooglePage(
        foreground = foreground,
        pending = pending,
        clientId = GoogleAnswerCases.clientId,
        returnAddress = "http://localhost:8099/google-return.html",
        openTab = { from, address ->
            opened += from to URI(address).query.split('&').associate { it.substringBefore('=') to it.substringAfter('=') }
            hasBrowser
        },
    )

    private val state get() = opened.last().second.getValue("state")

    private fun goodAnswer() = GoogleAnswer.Token(state, GoogleAnswerCases.emailOnlyToken(opened.last().second.getValue("nonce")))

    /** Google's page lies over the app. */
    private fun TestScope.ask() = async { sut.ask() }.also {
        runCurrent()
        foreground.onActivityPaused(activity)
    }

    private fun codeOf(answer: Either<SdkFailure, GoogleIdToken>) = answer.leftOrNull()?.code

    @Test
    fun gives_the_token_with_the_raw_nonce_whose_hash_google_has_seen() = runTest {
        val answer = ask()
        val token = goodAnswer()

        assertTrue(pending.offer(token))

        val proof = assertNotNull(answer.await().getOrNull())
        assertEquals(activity, opened.single().first)
        assertEquals(token.idToken, proof.idToken)
        assertEquals(opened.single().second["nonce"], GoogleAttempt(rawNonce = proof.rawNonce).nonceHash)
        assertFalse(proof.rawNonce in opened.single().second.values)
    }

    @Test
    fun a_token_of_another_attempt_is_refused() = runTest {
        val answer = ask()

        pending.offer(GoogleAnswer.Token(state, GoogleAnswerCases.emailOnlyToken(GoogleAnswerCases.nonceHash)))

        assertEquals("google-token-refused", codeOf(answer.await()))
    }

    @Test
    fun names_what_google_and_the_teacher_refused() = runTest {
        mapOf("access_denied" to "user-cancelled", "invalid_request" to "google-refused", "cancelled" to "google-refused")
            .forEach { (error, code) ->
                val answer = ask()
                pending.offer(GoogleAnswer.Refused(state, error))
                assertEquals(code, codeOf(answer.await()), error)
                foreground.onActivityResumed(activity)
            }
    }

    @Test
    fun coming_back_without_an_answer_is_cancelled() = runTest {
        val answer = ask()

        foreground.onActivityResumed(activity)

        assertEquals(cancelled, answer.await())
        assertFalse(pending.offer(goodAnswer()), "a late answer finds nobody")
    }

    /** The Activity comes back right after the answer, before any coroutine has seen it. */
    @Test
    fun an_answer_just_before_the_return_wins() = runTest {
        val answer = ask()

        pending.offer(goodAnswer())
        foreground.onActivityResumed(activity)

        assertTrue(answer.await().isRight())
    }

    @Test
    fun a_destroyed_activity_ends_the_wait() = runTest {
        val answer = ask()

        foreground.onActivityDestroyed(activity)

        assertEquals(cancelled, answer.await())
    }

    @Test
    fun without_a_browser_or_an_activity_nothing_waits() = runTest {
        hasBrowser = false
        assertEquals("browser-not-opened", codeOf(sut.ask()))
        assertFalse(pending.offer(goodAnswer()))

        foreground.onActivityDestroyed(activity)
        assertEquals("no-activity", codeOf(sut.ask()))
        assertEquals(1, opened.size)
    }

    @Test
    fun a_caller_which_gives_up_leaves_no_attempt_behind() = runTest {
        val answer = ask()

        answer.cancel()
        runCurrent()

        assertFalse(pending.offer(goodAnswer()))
    }

    @Test
    fun ends_after_five_minutes_also_if_nobody_ever_comes_back() = runTest {
        val answer = async { sut.ask() }
        runCurrent()

        advanceTimeBy(5.minutes)
        assertFalse(answer.isCompleted)
        runCurrent()

        assertEquals(cancelled, answer.await())
        assertEquals(5.minutes.inWholeMilliseconds, currentTime)
        assertFalse(pending.offer(goodAnswer()))
    }

    /** The queue of account calls waits with the page, and it cannot be cancelled from outside. */
    @Test
    fun after_the_limit_the_next_account_call_runs() = runTest {
        val fake = FakeAccountGateway(canSignInWithGoogle = true).apply { register("t@school.org", "password", uid = "uid-1") }
        val gateway = object : AccountGateway by fake {
            override suspend fun signInWithGoogle(): Either<SdkFailure, Unit> = sut.ask().map { }
        }
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler))
        val service = SdkAccountService(gateway, FakeSignedInAccountDao(), scope)
        val google = async { service.signInWithGoogle() }
        val password = async { service.signIn("t@school.org", "password") }
        runCurrent()
        assertFalse(password.isCompleted)

        advanceTimeBy(5.minutes)
        runCurrent()

        assertEquals(ProviderSignInError.Cancelled.left(), google.await())
        assertTrue(password.await().isRight())
    }
}
