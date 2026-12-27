package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An account keeps only its email (#279): whatever name or picture the user has is removed. */
@OptIn(ExperimentalCoroutinesApi::class)
class SdkAccountProfileTest {
    private val gateway = FakeAccountGateway(canSignInWithGoogle = true).apply {
        register(MAIL, PASSWORD, uid = "uid-1")
        googleAddress = GOOGLE
        googleSendsProfile = true
    }
    private val marker = FakeSignedInAccountDao()

    private fun TestScope.service() = SdkAccountService(
        gateway,
        marker,
        CoroutineScope(backgroundScope.coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler)),
    )

    @Test
    fun a_google_sign_in_leaves_no_name_or_picture() = runTest {
        val sut = service()

        assertTrue(sut.signInWithGoogle().isRight())

        assertFalse(gateway.hasProfile(GOOGLE))
    }

    @Test
    fun a_password_sign_in_removes_what_an_earlier_google_sign_in_left() = runTest {
        gateway.giveProfile(MAIL)

        assertTrue(service().signIn(MAIL, PASSWORD).isRight())

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun an_account_from_before_is_cleaned_when_the_app_starts() = runTest {
        gateway.giveProfile(MAIL)
        gateway.switchUser(MAIL)

        service()

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun a_sign_in_which_ends_after_its_call_is_cleaned_too() = runTest {
        service()
        gateway.giveProfile(MAIL)

        // As the SDK does for a browser tab whose caller has given up
        gateway.switchUser(MAIL)

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun reload_removes_a_name_that_came_from_another_device() = runTest {
        val sut = service()
        sut.signIn(MAIL, PASSWORD)
        gateway.giveProfile(MAIL)

        assertTrue(sut.reload().isRight())

        assertFalse(gateway.hasProfile(MAIL))
    }

    @Test
    fun a_failed_removal_keeps_the_sign_in_and_is_repeated_at_the_next_start() = runTest {
        gateway.failures["remove profile"] = "network-request-failed"
        val sut = service()

        assertTrue(sut.signInWithGoogle().isRight())

        assertTrue(sut.session.value is AccountSession.SignedIn)
        assertTrue(gateway.hasProfile(GOOGLE))
        gateway.failures.clear()
        service()
        assertFalse(gateway.hasProfile(GOOGLE))
    }

    @Test
    fun a_removal_hanging_at_start_does_not_hold_up_googles_button() = runTest {
        gateway.giveProfile(MAIL)
        gateway.switchUser(MAIL)
        val answer = CompletableDeferred<Unit>()
        gateway.gate = answer
        val sut = service()
        gateway.gate = null

        assertTrue(sut.signInWithGoogle().isRight())

        answer.complete(Unit)
    }

    @Test
    fun a_sign_out_during_a_removal_stays_signed_out() = runTest {
        gateway.giveProfile(MAIL)
        gateway.switchUser(MAIL)
        val answer = CompletableDeferred<Unit>()
        gateway.gate = answer
        val sut = service()

        assertTrue(sut.signOut().isRight())
        answer.complete(Unit)

        assertEquals(AccountSession.SignedOut, sut.session.value)
    }

    @Test
    fun nothing_is_sent_for_a_user_without_name_or_picture() = runTest {
        val sut = service()

        sut.signIn(MAIL, PASSWORD)
        sut.reload()

        assertEquals(0, gateway.calls.count { it == "remove profile" })
    }

    private companion object {
        const val MAIL = "teacher@school.org"
        const val GOOGLE = "google@school.org"
        const val PASSWORD = "secret-password"
    }
}
