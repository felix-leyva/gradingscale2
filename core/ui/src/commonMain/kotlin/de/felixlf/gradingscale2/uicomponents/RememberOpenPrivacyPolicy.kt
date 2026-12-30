package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import arrow.core.Either

/** The page registered for the Play listing: change both together. */
const val PRIVACY_POLICY_URL = "https://docs.google.com/document/d/1r_90vOw0WLOEutsSwYxe2cukSGP8iGjisfmhQCghCHo"

/** One place opens the page, so that every link and row leads to the same one. */
@Composable
fun rememberOpenPrivacyPolicy(): () -> Unit {
    val uriHandler = LocalUriHandler.current
    // A device with nothing to open a link with throws; the tap then does nothing instead of crashing.
    return remember(uriHandler) { { Either.catch { uriHandler.openUri(PRIVACY_POLICY_URL) } } }
}
