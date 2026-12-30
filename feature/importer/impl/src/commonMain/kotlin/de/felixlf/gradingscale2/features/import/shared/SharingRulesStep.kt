package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand

/** The app's sharing rules: to accept while an item waits for that, else to read when the link was tapped. */
@Composable
internal fun SharingRulesStep(
    rulesWindow: (@Composable (isReading: Boolean, onAccepted: () -> Unit, onDismiss: () -> Unit) -> Unit)?,
    isAwaited: Boolean,
    isReading: Boolean,
    onCommand: (SharedImportCommand) -> Unit,
    onCloseReading: () -> Unit,
) {
    if (isAwaited) {
        rulesWindow?.invoke(
            false,
            { onCommand(SharedImportCommand.RulesAccepted) },
            { onCommand(SharedImportCommand.RulesDismissed) },
        )
    } else if (isReading) {
        rulesWindow?.invoke(true, {}, onCloseReading)
    }
}
