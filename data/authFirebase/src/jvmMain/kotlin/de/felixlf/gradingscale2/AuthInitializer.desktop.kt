@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2

import android.app.Application
import com.google.firebase.FirebasePlatform
import de.felixlf.gradingscale2.entities.network.AuthInitializer
import de.felixlf.gradingscale2.secrets.desktopSecretStore
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.FirebaseOptions
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize

internal actual class AuthInitializerImpl : AuthInitializer {
    actual override operator fun invoke() {
        val firebaseOptions =
            FirebaseOptions(
                projectId = BuildResources.FIREBASE_PROJECT_ID,
                applicationId = BuildResources.FIREBASE_APP_ID,
                apiKey = BuildResources.FIREBASE_API_KEY,
            )
        initializeDesktopFirebase(firebaseOptions)
    }
}

private val desktopFirebaseInitLock = Any()
private val defaultSessionPlatform: FirebasePlatform by lazy { SessionFirebasePlatform(desktopSecretStore()) }

internal fun initializeDesktopFirebase(
    options: FirebaseOptions,
    platform: FirebasePlatform = defaultSessionPlatform,
) {
    synchronized(desktopFirebaseInitLock) {
        val application = Application()
        if (Firebase.apps(application).isNotEmpty()) return
        FirebasePlatform.initializeFirebasePlatform(platform)
        Firebase.initialize(application, options)
    }
}
