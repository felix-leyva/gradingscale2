package de.felixlf.gradingscale2.account

import android.app.Activity
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import arrow.core.Either

/**
 * Opens [address] in a tab over the app, or in the browser app if the default browser has no such tabs. False if no
 * browser opens it. What went wrong is not told on: such an exception quotes the address.
 */
internal fun openBrowserTab(activity: Activity, address: String): Boolean = Either.catch {
    val tab = CustomTabsIntent.Builder().build()
    tab.intent.setPackage(CustomTabsClient.getPackageName(activity, null))
    tab.launchUrl(activity, Uri.parse(address))
}.isRight()
