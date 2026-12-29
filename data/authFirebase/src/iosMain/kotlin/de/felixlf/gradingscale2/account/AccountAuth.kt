@file:OptIn(ExperimentalForeignApi::class)

package de.felixlf.gradingscale2.account

import cocoapods.FirebaseAuth.FIRAuth
import cocoapods.FirebaseCore.FIRApp
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.app
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.auth
import kotlinx.cinterop.ExperimentalForeignApi

/** The Auth instance of the [ACCOUNT_APP_NAME] app; native calls because GitLive cannot copy app options on iOS. */
internal fun accountAuth(): FirebaseAuth {
    if (FIRApp.appNamed(ACCOUNT_APP_NAME) == null) {
        FIRApp.configureWithName(ACCOUNT_APP_NAME, FIRApp.defaultApp()!!.options)
    }
    val auth = Firebase.auth(Firebase.app(ACCOUNT_APP_NAME))
    // Sets the mail language, and must stay here: it blocks until the stored user is loaded from the keychain,
    // so the gateway cannot read "no user" before that and report a sign-out.
    // Not `auth.ios`: GitLive 2.7.0 answers that with the default app's Auth.
    FIRAuth.authWithApp(FIRApp.appNamed(ACCOUNT_APP_NAME) as objcnames.classes.FIRApp).useAppLanguage()
    return auth
}
