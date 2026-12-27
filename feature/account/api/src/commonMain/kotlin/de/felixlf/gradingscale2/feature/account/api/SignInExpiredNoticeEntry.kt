package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What the teacher has to do about the account: sign in again, or finish deleting it, which comes first. Draws nothing
 * otherwise, so a screen can place it unconditionally.
 */
fun interface SignInExpiredNoticeEntry {
    @Composable
    operator fun invoke(modifier: Modifier, onSignInAgain: () -> Unit, onFinishDeletion: () -> Unit)
}
