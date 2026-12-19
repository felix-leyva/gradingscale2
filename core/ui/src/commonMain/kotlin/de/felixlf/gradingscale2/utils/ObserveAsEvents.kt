package de.felixlf.gradingscale2.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Collects edge-triggered one-off impulses safely across lifecycle transitions using
 * `repeatOnLifecycle(Lifecycle.State.STARTED)` and `Dispatchers.Main.immediate`, preventing
 * prompt-cancellation event loss on buffered channels.
 */
@Composable
fun <E> ObserveAsEvents(
    flow: Flow<E>,
    key1: Any? = null,
    onEvent: (E) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnEvent by rememberUpdatedState(onEvent)

    LaunchedEffect(flow, lifecycleOwner.lifecycle, key1) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) {
                flow.collect { event ->
                    latestOnEvent(event)
                }
            }
        }
    }
}
