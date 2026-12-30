package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.sharing.api.SharingRulesWindowEntry
import org.koin.compose.koinInject

/** The sharing rules the Import tab may open, or null in a build that offers no sharing. */
@Composable
internal fun rulesWindowFor(): (@Composable (isReading: Boolean, onAccepted: () -> Unit, onDismiss: () -> Unit) -> Unit)? {
    if (!koinInject<SharingAvailability>().isAvailable) return null
    val rulesWindow = koinInject<SharingRulesWindowEntry>()
    return { isReading, onAccepted, onDismiss -> rulesWindow(isReading, onAccepted, onDismiss) }
}
