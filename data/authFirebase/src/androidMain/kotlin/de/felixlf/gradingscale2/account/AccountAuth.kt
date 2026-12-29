package de.felixlf.gradingscale2.account

import android.content.Context
import com.google.firebase.FirebaseApp
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.auth
import com.google.firebase.auth.FirebaseAuth as AndroidFirebaseAuth

/** The Auth instance of the [ACCOUNT_APP_NAME] app; native calls because GitLive copies app options incompletely. */
internal fun accountAuth(context: Context): FirebaseAuth {
    val app = FirebaseApp.getApps(context).firstOrNull { it.name == ACCOUNT_APP_NAME }
        ?: FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, ACCOUNT_APP_NAME)
    // Language of the confirmation and reset mails
    nativeAccountAuth().useAppLanguage()
    return Firebase.auth(Firebase.app(ACCOUNT_APP_NAME))
}

/**
 * The account app's Auth, for what only the Android SDK offers. Not `auth.android`: GitLive 2.7.0 answers that with
 * the default app's Auth, which holds the anonymous session. Call [accountAuth] first, it creates the app.
 */
internal fun nativeAccountAuth(): AndroidFirebaseAuth =
    AndroidFirebaseAuth.getInstance(FirebaseApp.getInstance(ACCOUNT_APP_NAME))
