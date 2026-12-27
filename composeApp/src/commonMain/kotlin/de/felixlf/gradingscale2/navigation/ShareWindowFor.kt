package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import org.koin.compose.koinInject

/**
 * The share window a screen may open for one of its items, or null in a build that offers no sharing. It gets no sign-in
 * window yet: a window over this window needs tests of its own.
 */
@Composable
internal fun shareWindowFor(
    targetOf: (id: String) -> ShareTarget,
): (@Composable (id: String, onDismiss: () -> Unit) -> Unit)? {
    if (!koinInject<SharingAvailability>().isAvailable) return null
    val shareWindow = koinInject<ShareWindowEntry>()
    return { id, onDismiss -> shareWindow(targetOf(id), onDismiss, signInWindow = null) }
}
