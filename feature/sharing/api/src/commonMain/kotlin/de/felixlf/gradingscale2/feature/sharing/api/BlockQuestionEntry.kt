package de.felixlf.gradingscale2.feature.sharing.api

import androidx.compose.runtime.Composable

/** Asks before who shared [ModerationTarget] is blocked. It blocks nobody itself: onBlock is the yes. */
fun interface BlockQuestionEntry {
    @Composable
    operator fun invoke(target: ModerationTarget, onBlock: () -> Unit, onDismiss: () -> Unit)
}
