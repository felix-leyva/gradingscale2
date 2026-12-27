package de.felixlf.gradingscale2.account

import arrow.core.left
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GitLiveFailuresTest {
    private suspend fun failureOf(cause: Exception) = gitLiveCall<Unit> { throw cause }

    @Test
    fun gitlive_exceptions_to_codes() = runTest {
        assertEquals(SdkFailure("network-request-failed").left(), failureOf(FirebaseNetworkException("no route")))
        assertEquals(SdkFailure("too-many-requests").left(), failureOf(FirebaseTooManyRequestsException("slow down")))
        assertEquals(SdkFailure("user-disabled").left(), failureOf(FirebaseAuthException("ERROR_USER_DISABLED", "teacher@school.org")))
        assertEquals(SdkFailure("illegalstateexception").left(), failureOf(IllegalStateException("teacher@school.org")))
        assertFailsWith<CancellationException> { failureOf(CancellationException("left the screen")) }
    }

    /** Android reports some rejections, such as of a deleted account, only in the message. */
    @Test
    fun server_code_in_the_message_of_a_codeless_firebase_exception() = runTest {
        val deleted = failureOf(FirebaseException("An internal error has occurred. [ INVALID_REFRESH_TOKEN ]"))
        assertEquals(SdkFailure("invalid-refresh-token").left(), deleted)
        assertEquals(SdkFailure("token-expired").left(), failureOf(FirebaseException("[TOKEN_EXPIRED]")))
        assertEquals(
            SdkFailure("weak-password").left(),
            failureOf(FirebaseException("An internal error has occurred. [ WEAK_PASSWORD : teacher@school.org [SECRET] ]")),
        )
    }

    @Test
    fun nothing_else_is_read_from_a_message() = runTest {
        listOf(
            "An internal error has occurred. INVALID_REFRESH_TOKEN",
            "[ teacher@school.org ]",
            "[ Invalid_Token ]",
            "[ INVALID_REFRESH_TOKEN teacher@school.org ]",
        ).forEach { assertEquals(SdkFailure("firebaseexception").left(), failureOf(FirebaseException(it)), it) }
        assertEquals(
            SdkFailure("illegalstateexception").left(),
            failureOf(IllegalStateException("[ INVALID_REFRESH_TOKEN ]")),
        )
    }
}
