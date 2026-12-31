package de.felixlf.gradingscale2.account

import arrow.core.Either
import java.net.URI

/**
 * The page of our web app to which Google sends its answer. Null without a usable address (https, or http to this
 * computer): then there is no Google button. It has to be registered at Google letter by letter.
 */
internal fun googleReturnAddress(webApp: String): String? {
    val address = Either.catch { URI(webApp.trim().trimEnd('/')) }.getOrNull() ?: return null
    val isSecure = address.scheme == "https" && !address.host.isNullOrEmpty()
    val isThisComputer = address.scheme == "http" && address.host in setOf("127.0.0.1", "localhost")
    val isPlain = address.rawQuery == null && address.rawFragment == null && address.rawUserInfo == null
    return "$address/google-return.html".takeIf { (isSecure || isThisComputer) && isPlain }
}
