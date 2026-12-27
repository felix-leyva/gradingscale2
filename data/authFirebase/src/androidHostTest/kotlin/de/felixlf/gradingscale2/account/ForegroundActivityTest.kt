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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundActivityTest {
    private val sut = ForegroundActivity()
    private val app = Activity()
    private val hidden = Activity()
    private val cancelled = SdkFailure("cancelled").left()

    private suspend fun shownOn(): Either<SdkFailure, Activity> = sut.showDialog { it.right() }

    private fun TestScope.openDialog(answer: CompletableDeferred<String>) =
        async { sut.showDialog { answer.await().right() } }.also { runCurrent() }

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
    fun an_activity_on_top_does_not_end_the_dialog() = runTest {
        sut.onActivityResumed(app)
        val answer = CompletableDeferred<String>()
        val dialog = openDialog(answer)

        sut.onActivityResumed(hidden)
        runCurrent()
        assertFalse(dialog.isCompleted)
        sut.onActivityDestroyed(hidden)
        runCurrent()
        assertFalse(dialog.isCompleted)

        answer.complete("token")
        assertEquals("token".right(), dialog.await())
    }

    @Test
    fun destroying_the_asked_activity_ends_the_dialog_even_below_another() = runTest {
        sut.onActivityResumed(app)
        var isAsking = false
        val dialog = async {
            sut.showDialog<Unit> {
                isAsking = true
                try {
                    CompletableDeferred<Nothing>().await()
                } finally {
                    isAsking = false
                }
            }
        }
        runCurrent()
        assertTrue(isAsking)
        sut.onActivityResumed(hidden)

        sut.onActivityDestroyed(app)

        assertEquals(cancelled, dialog.await())
        assertFalse(isAsking, "the dialog itself was cancelled too")
    }

    @Test
    fun a_token_that_arrived_survives_the_end_of_the_activity() = runTest {
        sut.onActivityResumed(app)
        val answer = CompletableDeferred<String>()
        val dialog = openDialog(answer)

        answer.complete("token")
        runCurrent()
        sut.onActivityDestroyed(app)

        assertEquals("token".right(), dialog.await())
    }
}
