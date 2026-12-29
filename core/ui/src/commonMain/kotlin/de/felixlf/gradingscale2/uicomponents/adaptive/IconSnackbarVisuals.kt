package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.ui.graphics.vector.ImageVector

/** A message with an [icon] before it, on [AppSnackbarHost]. The icon says nothing that the message does not say. */
data class IconSnackbarVisuals(
    override val message: String,
    val icon: ImageVector,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
) : SnackbarVisuals {
    override val withDismissAction: Boolean = false
}
