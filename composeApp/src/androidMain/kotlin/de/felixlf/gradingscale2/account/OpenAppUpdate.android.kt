package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import arrow.core.Either

private const val STORE_PAGE = "https://play.google.com/store/apps/details?id="

/** The page of the installed app in the Play Store. A device without anything which opens it does nothing. */
@Composable
internal actual fun rememberOpenAppUpdate(): (() -> Unit)? {
    val uriHandler = LocalUriHandler.current
    val applicationId = LocalContext.current.packageName
    return remember(uriHandler, applicationId) { openerOf(uriHandler, "$STORE_PAGE$applicationId") }
}

private fun openerOf(uriHandler: UriHandler, page: String): () -> Unit = { Either.catch { uriHandler.openUri(page) } }
