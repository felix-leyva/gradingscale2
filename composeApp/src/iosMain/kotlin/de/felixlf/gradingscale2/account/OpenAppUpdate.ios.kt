package de.felixlf.gradingscale2.account

import androidx.compose.runtime.Composable

/** No button: the app has no address in the App Store yet. */
@Composable
internal actual fun rememberOpenAppUpdate(): (() -> Unit)? = null
