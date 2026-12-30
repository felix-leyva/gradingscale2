package de.felixlf.gradingscale2.features.settings

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.rememberOpenPrivacyPolicy

/** See `SettingsWindowEntry`. */
@Composable
internal fun SettingsWindow(onDismiss: () -> Unit) {
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss) {
        SettingsContent(
            layout = layout,
            version = BuildConfigs.VERSION_NAME,
            onOpenPrivacyPolicy = rememberOpenPrivacyPolicy(),
            onClose = onDismiss,
        )
    }
}
