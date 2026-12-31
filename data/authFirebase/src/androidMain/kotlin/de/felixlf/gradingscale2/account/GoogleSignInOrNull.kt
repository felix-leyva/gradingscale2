package de.felixlf.gradingscale2.account

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.auth.FirebaseAuth
import de.felixlf.gradingscale2.BuildResources
import kotlinx.coroutines.tasks.await

/**
 * Null if google-services.json has no web OAuth client, or without the address of our web app, which takes Google's
 * answer: then there is no Google button.
 */
internal fun googleSignInOrNull(
    context: Context,
    foreground: ForegroundActivity,
    pending: PendingGoogleAnswer,
    auth: FirebaseAuth,
): GoogleSignIn? {
    val clientId = webClientId(context) ?: return null
    val returnAddress = googleReturnAddress(BuildResources.WEB_APP_URL) ?: return null
    return BrowserGoogleSignIn(
        page = BrowserGooglePage(foreground, pending, clientId, returnAddress, ::openBrowserTab),
        signInWith = { token -> browserCall { auth.signInWithCredential(googleCredential(token)).await() } },
        currentUser = { auth.currentUser?.let(::FirebaseGoogleUser) },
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
private fun webClientId(context: Context): String? {
    val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (id == 0) null else context.getString(id).trim().ifEmpty { null }
}
