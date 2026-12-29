package de.felixlf.gradingscale2.account

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import arrow.core.left
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.tasks.await

/** Null if google-services.json has no web OAuth client, then Google is not set up. */
internal fun googleSignInOrNull(context: Context, foreground: ForegroundActivity, auth: FirebaseAuth): GoogleSignIn? {
    if (!hasWebClient(context)) return null
    // Asks for the account every time: without it Google silently takes the one the browser knows.
    val provider = OAuthProvider.newBuilder("google.com", auth)
        .setScopes(listOf("email"))
        .addCustomParameter("prompt", "select_account")
        .build()
    return BrowserGoogleSignIn(
        foreground = foreground,
        open = { activity -> browserCall { auth.startActivityForSignInWithProvider(activity, provider).await() } },
        reopen = { activity ->
            auth.currentUser?.let { user -> browserCall { user.startActivityForReauthenticateWithProvider(activity, provider).await() } }
                ?: SdkFailure(SdkFailureCodes.NO_USER).left()
        },
        openToLink = { activity ->
            auth.currentUser?.let { user -> browserCall { user.startActivityForLinkWithProvider(activity, provider).await() } }
                ?: SdkFailure(SdkFailureCodes.NO_USER).left()
        },
        isOffline = { !hasNetwork(context) },
    )
}

/** A network which claims to reach the internet; whether it does, only the request shows. */
private fun hasNetwork(context: Context): Boolean {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
    return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

/** By name, because the google-services plugin creates this text in the app module, and only if there is a client. */
@SuppressLint("DiscouragedApi")
private fun hasWebClient(context: Context): Boolean {
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return id != 0 && context.getString(id).isNotBlank()
}
