package de.felixlf.gradingscale2.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.BuildConfigs
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.rememberOpenPrivacyPolicy
import de.felixlf.gradingscale2.utils.dialogScopedViewModel

/** See `SettingsWindowEntry`. */
@Composable
internal fun SettingsWindow(
    onDismiss: () -> Unit,
    accountRow: (@Composable () -> Unit)?,
    viewModel: SettingsViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss) {
        SettingsContent(
            uiState = uiState,
            layout = layout,
            version = BuildConfigs.VERSION_NAME,
            onOpenPrivacyPolicy = rememberOpenPrivacyPolicy(),
            onClose = onDismiss,
            accountRow = accountRow,
            onCommand = viewModel::sendCommand,
        )
    }
}
