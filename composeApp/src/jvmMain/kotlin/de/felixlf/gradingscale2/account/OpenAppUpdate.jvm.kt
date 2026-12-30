package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import arrow.core.Either

private const val DOWNLOAD_PAGE = "https://felix-leyva.github.io/gradingscale2/download"

/** The download page. A desktop without a browser does nothing. */
@Composable
internal actual fun rememberOpenAppUpdate(): (() -> Unit)? {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) { { Either.catch { uriHandler.openUri(DOWNLOAD_PAGE) } } }
}
