package de.felixlf.gradingscale2.account

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Where `google-return.html` of the web app brings Google's answer back (`google-return-app.js` has the address). Shows
 * nothing. Any app and any web page can call it: without the state of the waiting attempt it only opens the app.
 *
 * The answer comes in the intent's extras, never in its address, which Android writes to the system log (#448).
 *
 * Declared in `androidApp`'s manifest, and switched off there in a build without accounts.
 */
class GoogleReturnActivity : Activity(), KoinComponent {
    private val pending: PendingGoogleAnswer by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Before the app's own Activity comes back, which would end the wait as cancelled.
        readGoogleAnswer { intent?.getStringExtra(it) }?.let(pending::offer)
        openApp()
        finish()
    }

    /** The flags close the browser tab, which lies over the app's Activity, and keep that Activity. */
    private fun openApp() {
        val app = packageManager.getLaunchIntentForPackage(packageName) ?: return
        startActivity(app.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
