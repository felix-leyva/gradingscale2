package de.felixlf.gradingscale2.account

import android.app.Activity
import androidx.credentials.Credential
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/** Google's own dialog; [prompt] and [parse] are seams, because neither works in a host test. */
internal class CredentialManagerTokenSource(
    private val foreground: ForegroundActivity,
    private val prompt: suspend (Activity) -> Credential,
    private val parse: (CustomCredential) -> GoogleIdToken,
) : GoogleIdTokenSource {
    override suspend fun ask(): Either<SdkFailure, GoogleIdToken> = foreground.showDialog { activity ->
        Either.catch { prompt(activity) }.mapLeft(::dialogFailure).flatMap(::tokenOf)
    }

    private fun tokenOf(credential: Credential): Either<SdkFailure, GoogleIdToken> =
        if (credential is CustomCredential && credential.type in googleTypes) {
            Either.catch { parse(credential) }.mapLeft { SdkFailure("google-token-unreadable") }
        } else {
            SdkFailure("google-other-credential").left()
        }

    private companion object {
        /** Which of the two comes depends on the dialog that Google Play chooses. */
        val googleTypes = setOf(
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
            GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
        )
    }
}

/** Play services tell "no network" only by their status 7 in the message; nothing else is read from it. */
private val networkStatus = Regex("""(?:^|\s)(?:7:|\[7])""")

/** Google reports some set-up mistakes, such as a wrong SHA, as a cancellation; they look the same here. */
private fun dialogFailure(cause: Throwable): SdkFailure = when (cause) {
    is GetCredentialCancellationException -> SdkFailure(SdkFailureCodes.CANCELLED)

    is GetCredentialInterruptedException ->
        SdkFailure(if (networkStatus.containsMatchIn(cause.message.orEmpty())) "network-request-failed" else "google-interrupted")

    is NoCredentialException -> SdkFailure("google-no-credential")

    is GetCredentialProviderConfigurationException -> SdkFailure("google-provider-configuration")

    is GetCredentialException -> SdkFailure("google-dialog-failed")

    else -> SdkFailureCodes.failure(cause::class.simpleName ?: "unknown")
}
