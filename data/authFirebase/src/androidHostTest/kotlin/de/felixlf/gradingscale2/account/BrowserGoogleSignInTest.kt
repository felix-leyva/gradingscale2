package de.felixlf.gradingscale2.account

import android.app.Activity
import arrow.core.left
import arrow.core.right
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWebException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrowserGoogleSignInTest {
    private val activity = Activity()
    private val foreground = ForegroundActivity().also { it.onActivityResumed(activity) }

    @Test
    fun the_page_opens_from_the_activity_in_front() = runTest {
        val asked = mutableListOf<Pair<String, Activity>>()
        val sut = BrowserGoogleSignIn(
            foreground = foreground,
            open = { asked.add("open" to it).let { Unit.right() } },
            reopen = { asked.add("reopen" to it).let { Unit.right() } },
            openToLink = { asked.add("link" to it).let { Unit.right() } },
            isOffline = { false },
        )

        assertEquals(Unit.right(), sut.signIn())
        assertEquals(Unit.right(), sut.reauthenticate())
        assertEquals(Unit.right(), sut.link())

        assertEquals(listOf("open" to activity, "reopen" to activity, "link" to activity), asked)
    }

    @Test
    fun without_a_network_no_page_opens_and_it_says_so() = runTest {
        val sut = BrowserGoogleSignIn(
            foreground = foreground,
            open = { error("opened") },
            reopen = { error("opened") },
            openToLink = { error("opened") },
            isOffline = { true },
        )

        assertEquals(SdkFailure("network-request-failed").left(), sut.signIn())
        assertEquals(SdkFailure("network-request-failed").left(), sut.reauthenticate())
        assertEquals(SdkFailure("network-request-failed").left(), sut.link())
    }

    @Test
    fun a_destroyed_activity_ends_the_wait_as_cancelled() = runTest {
        val sut = BrowserGoogleSignIn(
            foreground = foreground,
            open = { awaitCancellation() },
            reopen = { awaitCancellation() },
            openToLink = { awaitCancellation() },
            isOffline = { false },
        )
        val answer = async { sut.signIn() }
        runCurrent()

        foreground.onActivityDestroyed(activity)

        assertEquals(SdkFailure(SdkFailureCodes.CANCELLED).left(), answer.await())
    }

    @Test
    fun a_closed_tab_is_told_apart_from_other_failures() = runTest {
        val closed = browserCall { throw FirebaseAuthWebException("ERROR_WEB_CONTEXT_CANCELED", "teacher@school.org") }
        val disabled = browserCall { throw FirebaseAuthException("ERROR_USER_DISABLED", "teacher@school.org") }

        assertEquals(SdkFailure("web-context-canceled").left(), closed)
        assertEquals(SdkFailure("user-disabled").left(), disabled)
        assertFailsWith<CancellationException> { browserCall { throw CancellationException("left the screen") } }
    }

    @Test
    fun an_address_with_another_sign_in_is_kept() = runTest {
        // `zza` is how the SDK itself sets the address; obfuscated, so a new BoM may rename it
        val collision = FirebaseAuthUserCollisionException("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", "exists")
            .zza("teacher@school.org")

        val failure = browserCall { throw collision }

        assertEquals(SdkFailure("account-exists-with-different-credential", "teacher@school.org").left(), failure)
    }
}
