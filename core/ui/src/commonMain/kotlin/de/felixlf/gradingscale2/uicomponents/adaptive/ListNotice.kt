package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable

/** What the app says around the body of a list, such as that the data of a new device is on its way (#120). */
fun interface ListNotice {
    /** [hasNoRubric] and [isListEmpty] describe the screen; [content] is its body, which the notice places. */
    @Composable
    operator fun invoke(hasNoRubric: Boolean, isListEmpty: Boolean, content: @Composable () -> Unit)
}
