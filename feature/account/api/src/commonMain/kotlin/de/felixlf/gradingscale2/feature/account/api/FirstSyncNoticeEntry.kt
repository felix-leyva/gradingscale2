package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The cards of a new device (#120) around the body of a list: sign in to get the data, or the data is on its way. Otherwise
 * [invoke] draws only its content.
 */
fun interface FirstSyncNoticeEntry {
    /**
     * [hasNoRubric] and [isListEmpty] describe the screen. [content] is its body; while data is on its way to an empty list,
     * placeholders take its place.
     */
    @Composable
    operator fun invoke(
        modifier: Modifier,
        hasNoRubric: Boolean,
        isListEmpty: Boolean,
        onSignIn: () -> Unit,
        content: @Composable () -> Unit,
    )
}
