package de.felixlf.gradingscale2.account

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * Null if google-services.json has no web OAuth client, then Google is not set up. No nonce, on purpose:
 * Firebase's Google credential has no field to compare it with.
 */
internal fun googleIdTokenSourceOrNull(context: Context, foreground: ForegroundActivity): GoogleIdTokenSource? {
    val clientId = webClientId(context) ?: return null
    val request = GetCredentialRequest(listOf(GetSignInWithGoogleOption.Builder(clientId).build()))
    return CredentialManagerTokenSource(
        foreground = foreground,
        prompt = { activity -> CredentialManager.create(activity).getCredential(activity, request).credential },
        parse = { credential -> GoogleIdTokenCredential.createFrom(credential.data).let { GoogleIdToken(it.idToken, it.email) } },
    )
}

/** By name, because the google-services plugin creates this text in the app module, and only if there is a client. */
@SuppressLint("DiscouragedApi")
private fun webClientId(context: Context): String? {
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (id == 0) null else context.getString(id).ifBlank { null }
}
