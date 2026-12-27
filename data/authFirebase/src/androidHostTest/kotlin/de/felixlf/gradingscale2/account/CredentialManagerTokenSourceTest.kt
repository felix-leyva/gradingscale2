package de.felixlf.gradingscale2.account

import android.app.Activity
import android.os.Bundle
import androidx.credentials.Credential
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import arrow.core.left
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CredentialManagerTokenSourceTest {
    private val activity = Activity()

    private fun source(
        parse: (CustomCredential) -> GoogleIdToken = { GoogleIdToken("token of ${it.type}", "t@school.org") },
        prompt: suspend (Activity) -> Credential,
    ) = CredentialManagerTokenSource(ForegroundActivity().also { it.onActivityResumed(activity) }, prompt, parse)

    @Test
    fun both_google_types_give_the_token() = runTest {
        val types = listOf(
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
        )
        types.forEach { type ->
            var asked: Activity? = null
            val token = source {
                asked = it
                CustomCredential(type, Bundle())
            }.ask().getOrNull()

            assertEquals("token of $type", token?.value)
            assertEquals("t@school.org", token?.email)
            assertEquals(activity, asked)
        }
    }

    @Test
    fun another_credential_is_refused_unread() = runTest {
        val sut = source(parse = { error("must not be read") }) { CustomCredential("com.example.OTHER", Bundle()) }

        assertEquals(SdkFailure("google-other-credential").left(), sut.ask())
    }

    @Test
    fun an_unreadable_token_says_so() = runTest {
        val sut = source(parse = { error("t@school.org") }) {
            CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())
        }

        assertEquals(SdkFailure("google-token-unreadable").left(), sut.ask())
    }

    /** The messages are private: only the kind of the exception, and one status number, is read. */
    @Test
    fun exceptions_to_codes() = runTest {
        val message = "t@school.org"
        listOf(
            GetCredentialCancellationException("[16] $message") to "cancelled",
            NoCredentialException(message) to "google-no-credential",
            GetCredentialProviderConfigurationException(message) to "google-provider-configuration",
            GetCredentialInterruptedException(message) to "google-interrupted",
            GetCredentialInterruptedException("20: $message") to "google-interrupted",
            GetCredentialInterruptedException("17: $message") to "google-interrupted",
            GetCredentialInterruptedException("7: $message") to "network-request-failed",
            GetCredentialInterruptedException("During get sign-in intent, failure response from one tap: 7: ") to "network-request-failed",
            GetCredentialUnknownException("7: $message") to "google-dialog-failed",
            IllegalStateException(message) to "illegalstateexception",
        ).forEach { (cause, code) ->
            assertEquals(SdkFailure(code).left(), source { throw cause }.ask(), "$cause")
        }
    }

    @Test
    fun cancellation_of_the_caller_is_not_an_answer() = runTest {
        assertFailsWith<CancellationException> { source { throw CancellationException("left") }.ask() }
    }
}
