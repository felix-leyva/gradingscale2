package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What the teacher has to do about the account, one card at a time: finish deleting it, which comes first, sign in again,
 * or update the app. Draws nothing otherwise, so a screen can place it unconditionally. [onUpdate] is null where the app
 * cannot lead to an update; the card then has no button.
 */
fun interface SignInExpiredNoticeEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onSignInAgain: () -> Unit,
        onFinishDeletion: () -> Unit,
        onUpdate: (() -> Unit)?,
    )
}
