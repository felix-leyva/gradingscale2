package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable

/**
 * What "Update" of the sync notice does on this platform, or null where the app cannot lead to an update: the notice then
 * has no button. The same function for as long as the platform's way to open it stays the same.
 */
@Composable
internal expect fun rememberOpenAppUpdate(): (() -> Unit)?
