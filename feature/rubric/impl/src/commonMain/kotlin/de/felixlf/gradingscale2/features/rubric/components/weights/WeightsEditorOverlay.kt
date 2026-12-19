package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Adaptive weights editor overlay routing to a phone `ModalBottomSheet` or desktop `Dialog`.
 *
 * Hosts `WeightsEditorUIModelImpl` and `rememberCoroutineScope()` **above** `when (layout)` keyed on
 * [sessionKey] (never on mutable [siblings] content) so desktop window resizes and parent list refreshes
 * never wipe uncommitted weights, locks, focus, or active debounce timers.
 */
@Composable
internal fun WeightsEditorOverlay(
    scope: WeightsEditorScope,
    siblings: ImmutableList<Criterion>,
    initialFocusedIndex: Int,
    sessionKey: Any = scope,
    inUseWarning: String? = null,
    layout: CriteriaTreeLayout = currentCriteriaTreeLayout(),
    onApply: (ImmutableList<Double>) -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val uiModel = remember(sessionKey) {
        WeightsEditorUIModelImpl(
            scope = coroutineScope,
            editorScope = scope,
            siblings = siblings,
            initialFocusedIndex = initialFocusedIndex,
            inUseWarning = inUseWarning,
        )
    }

    val currentOnApply by rememberUpdatedState(onApply)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(uiModel.events, lifecycleOwner.lifecycle) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) {
                uiModel.events.collect { event ->
                    when (event) {
                        is WeightsEditorUIEvent.Applied -> currentOnApply(event.weights)
                        WeightsEditorUIEvent.Dismissed -> currentOnDismiss()
                    }
                }
            }
        }
    }

    when (layout) {
        CriteriaTreeLayout.Phone -> WeightsEditorSheet(uiModel = uiModel)
        CriteriaTreeLayout.Desktop -> WeightsEditorDialog(uiModel = uiModel)
    }
}
