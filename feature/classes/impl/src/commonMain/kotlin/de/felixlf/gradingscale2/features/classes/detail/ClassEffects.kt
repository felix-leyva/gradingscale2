package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIEvent
import de.felixlf.gradingscale2.utils.ObserveAsEvents

/**
 * One-shot events of a class (route or pane). Both are async answers, so neither is guarded by the resumed state
 * (#21 precedent): Archive / Delete succeeded → [onClosed]; a copy was created → [onCreated].
 */
@Composable
internal fun ClassEffects(
    viewModel: ClassViewModel,
    onClosed: (classId: String) -> Unit,
    onCreated: (classId: String) -> Unit,
) {
    val currentOnClosed by rememberUpdatedState(onClosed)
    val currentOnCreated by rememberUpdatedState(onCreated)
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is ClassUIEvent.Closed -> currentOnClosed(event.classId)
            is ClassUIEvent.ClassCreated -> currentOnCreated(event.classId)
        }
    }
}
