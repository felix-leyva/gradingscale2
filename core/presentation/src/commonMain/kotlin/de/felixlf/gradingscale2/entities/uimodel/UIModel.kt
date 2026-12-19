package de.felixlf.gradingscale2.entities.uimodel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Molecule-free UI model contract that exposes a pure [StateFlow] of [UIState], owns a lifecycle [scope],
 * and processes [UICommand]s. Legacy screens still backed by CashApp Molecule should implement [MoleculeUIModel].
 *
 * The dependencies required to produce the UI State should be provided in the constructor of the implementing class.
 */
interface UIModel<out UIState, in UICommand> {
    /**
     * The [CoroutineScope] that owns the lifecycle of this UI model.
     * When instantiating a ViewModel, pass this scope into the ViewModel constructor to link their lifecycles.
     */
    val scope: CoroutineScope

    /**
     * The UI [StateFlow] representing continuous screen state consumed by the UI.
     */
    val uiState: StateFlow<UIState>

    /**
     * Sends a command of type [UICommand] to the UI model.
     */
    fun sendCommand(command: UICommand)
}

typealias UIModelScope = CoroutineScope

/**
 * Converts a [kotlinx.coroutines.flow.StateFlow] of type [T] to a state exposing the value of type [T] in a composable function and represents its latest value.
 * Every time there would be new value posted into the Flow the returned State will be updated causing recomposition of every value usage.
 */
@Composable
fun <T> StateFlow<T>.asState(): T = asState(value)

/**
 * Converts a [kotlinx.coroutines.flow.Flow] of type [T] to a state exposing the value of type [T] in a composable function and represents its latest value.
 * Every time there would be new value posted into the Flow the returned State will be updated causing recomposition of every value usage.
 * @param initial the value of the state will have until the first flow value is emitted.
 */
@Composable
fun <T : R, R> Flow<T>.asState(initial: R): R = collectAsState(initial, EmptyCoroutineContext).value
