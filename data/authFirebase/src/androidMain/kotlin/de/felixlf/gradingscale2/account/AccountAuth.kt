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
    AndroidFirebaseAuth.getInstance(app).useAppLanguage()
    return Firebase.auth(Firebase.app(ACCOUNT_APP_NAME))
}
