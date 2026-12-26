package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Draws nothing unless the sign-in is expired, so a screen can place it unconditionally. */
fun interface SignInExpiredNoticeEntry {
    @Composable
    operator fun invoke(modifier: Modifier, onSignInAgain: () -> Unit)
}
