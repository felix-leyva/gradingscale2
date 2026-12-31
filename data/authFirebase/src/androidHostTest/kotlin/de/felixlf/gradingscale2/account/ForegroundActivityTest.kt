package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.Either
import arrow.core.left
import arrow.core.right
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundActivityTest {
    private val sut = ForegroundActivity()
    private val app = Activity()
    private val other = Activity()
    private var returns = 0

    private suspend fun shownOn(): Either<SdkFailure, Activity> = sut.show(onReturn = { returns++ }) { it.right() }

    private fun TestScope.openPage(answer: CompletableDeferred<String>) =
        async { sut.show(onReturn = { returns++ }) { answer.await().right() } }.also { runCurrent() }

    @Test
    fun no_activity_shows_nothing() = runTest {
        assertEquals(SdkFailure("no-activity").left(), shownOn())

        sut.onActivityCreated(app, null)
        assertEquals(SdkFailure("no-activity").left(), shownOn(), "not visible yet")

        sut.onActivityResumed(app)
        assertEquals(app.right(), shownOn())

        sut.onActivityDestroyed(app)
        assertEquals(SdkFailure("no-activity").left(), shownOn())
    }

    @Test
    fun a_new_activity_replaces_the_old_one_also_if_that_one_is_destroyed_later() = runTest {
        val old = Activity().also(sut::onActivityResumed)
        sut.onActivityResumed(app)

        sut.onActivityDestroyed(old)

        assertEquals(app.right(), shownOn())
    }

    @Test
    fun the_asked_activity_has_returned_once_something_covered_it() = runTest {
        sut.onActivityResumed(app)
        val answer = CompletableDeferred<String>()
        val page = openPage(answer)

        sut.onActivityResumed(app)
        assertEquals(0, returns, "nothing covered it")
        sut.onActivityPaused(app)
        assertEquals(0, returns, "still away")
        sut.onActivityResumed(app)
        assertEquals(1, returns)

        answer.complete("token")
        assertEquals("token".right(), page.await(), "the page alone decides how it ends")
    }

    /** The call waited in the queue while the teacher left the app; Android may then not open the browser at all. */
    @Test
    fun an_activity_which_was_away_from_the_start_has_returned_when_it_resumes() = runTest {
        sut.onActivityResumed(app)
        sut.onActivityPaused(app)
        val page = openPage(CompletableDeferred())
        assertEquals(0, returns, "still away")

        sut.onActivityResumed(other)
        assertEquals(0, returns, "another one")
        sut.onActivityResumed(app)

        assertEquals(1, returns)
        page.cancel()
    }

    @Test
    fun an_activity_which_came_back_before_the_page_is_not_away() = runTest {
        sut.onActivityResumed(app)
        sut.onActivityPaused(app)
        sut.onActivityResumed(app)
        val page = openPage(CompletableDeferred())

        sut.onActivityPaused(other)
        sut.onActivityResumed(app)

        assertEquals(0, returns)
        page.cancel()
    }

    @Test
    fun another_activity_is_no_return() = runTest {
        sut.onActivityResumed(app)
        val page = openPage(CompletableDeferred())

        sut.onActivityPaused(other)
        sut.onActivityResumed(other)
        sut.onActivityDestroyed(other)

        assertEquals(0, returns)
        page.cancel()
    }

    @Test
    fun a_destroyed_activity_counts_as_returned_even_below_another() = runTest {
        sut.onActivityResumed(app)
        val page = openPage(CompletableDeferred())
        sut.onActivityPaused(app)
        sut.onActivityResumed(other)

        sut.onActivityDestroyed(app)
        sut.onActivityDestroyed(app)

        assertEquals(1, returns)
        page.cancel()
    }

    @Test
    fun a_page_which_ended_hears_nothing_more() = runTest {
        sut.onActivityResumed(app)
        val answer = CompletableDeferred<String>()
        val page = openPage(answer)
        answer.complete("token")
        page.await()

        sut.onActivityPaused(app)
        sut.onActivityResumed(app)
        sut.onActivityDestroyed(app)

        assertEquals(0, returns)
    }
}
