package de.felixlf.gradingscale2.account

import arrow.core.left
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
}
