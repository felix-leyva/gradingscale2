package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import java.net.URI

/**
 * The sign-in page of the web app at [webApp], or null if desktop sign-in must not be offered: no address, or one which
 * would send the page over plain HTTP to another computer. Plain HTTP to this computer is for development.
 */
internal fun signInPageAddress(webApp: String): URI? {
    val address = Either.catch { URI(webApp.trim().trimEnd('/')) }.getOrNull() ?: return null
    val isSecure = address.scheme == "https" && !address.host.isNullOrEmpty()
    val isThisComputer = address.scheme == "http" && address.host in setOf("127.0.0.1", "localhost")
    val isPlain = address.rawQuery == null && address.rawFragment == null && address.rawUserInfo == null
    return if ((isSecure || isThisComputer) && isPlain) URI("$address/desktop-signin") else null
}
