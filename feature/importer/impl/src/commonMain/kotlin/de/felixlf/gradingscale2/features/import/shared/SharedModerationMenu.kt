package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.shared.SharedPreviewState

/** The app's menu behind "Report or block" for the item which is shown. */
internal fun interface SharedModerationMenu {
    @Composable
    operator fun invoke(shown: SharedPreviewState.Shown, expanded: Boolean, onDismiss: () -> Unit)
}
