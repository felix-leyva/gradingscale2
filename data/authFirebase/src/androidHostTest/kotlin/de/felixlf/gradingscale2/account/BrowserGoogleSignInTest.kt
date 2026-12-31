package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrowserGoogleSignInTest {
    /** What reached Firebase. */
    private val calls = mutableListOf<String>()
    private var user: GoogleUser? = User("uid-1")
    private var asked = 0
    private var isOffline = false

    /** What Google answers, and what happens meanwhile. */
    private var answer: () -> Either<SdkFailure, GoogleIdToken> = { GoogleIdToken("token", "nonce").right() }

    private inner class User(override val uid: String) : GoogleUser {
        override suspend fun reauthenticate(token: GoogleIdToken) = called("confirm $uid", token)

        override suspend fun link(token: GoogleIdToken) = called("add $uid", token)
    }

    private val sut = BrowserGoogleSignIn(
        page = {
            asked++
            answer()
        },
        signInWith = { called("sign in", it) },
        currentUser = { user },
        isOffline = { isOffline },
    )

    private fun called(what: String, token: GoogleIdToken): Either<SdkFailure, Unit> {
        calls += "$what ${token.idToken} ${token.rawNonce}"
        return Unit.right()
    }

    private suspend fun all() = listOf(sut.signIn(), sut.reauthenticate(), sut.link())

    @Test
    fun each_call_gives_firebase_the_token_and_its_nonce() = runTest {
        assertEquals(List(3) { Unit.right() }, all())

        assertEquals(listOf("sign in token nonce", "confirm uid-1 token nonce", "add uid-1 token nonce"), calls)
    }

    @Test
    fun without_a_network_no_page_opens_and_it_says_so() = runTest {
        isOffline = true

        assertEquals(List(3) { SdkFailure("network-request-failed").left() }, all())

        assertEquals(0, asked)
    }

    @Test
    fun without_a_good_token_nothing_reaches_firebase() = runTest {
        answer = { SdkFailure("google-token-refused").left() }

        assertEquals(List(3) { SdkFailure("google-token-refused").left() }, all())

        assertEquals(emptyList(), calls)
    }

    @Test
    fun only_a_sign_in_opens_the_page_without_a_user() = runTest {
        user = null

        assertEquals(SdkFailure(SdkFailureCodes.NO_USER).left(), sut.reauthenticate())
        assertEquals(SdkFailure(SdkFailureCodes.NO_USER).left(), sut.link())
        assertEquals(0, asked)

        assertEquals(Unit.right(), sut.signIn())
    }

    @Test
    fun the_answer_is_not_for_a_user_who_came_meanwhile() = runTest {
        listOf(User("uid-2"), null).forEach { later ->
            answer = {
                user = later
                GoogleIdToken("token", "nonce").right()
            }
            listOf(sut::reauthenticate, sut::link).forEach { call ->
                user = User("uid-1")
                assertEquals(SdkFailure(SdkFailureCodes.NO_USER).left(), call())
            }
        }

        assertEquals(emptyList(), calls)
    }

    @Test
    fun an_error_of_firebase_is_told_and_a_cancellation_is_not_swallowed() = runTest {
        val disabled = browserCall { throw FirebaseAuthException("ERROR_USER_DISABLED", "teacher@school.org") }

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
