package de.felixlf.gradingscale2.entities.features.rubric.grading

import arrow.core.Option
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * A screen switch with a remembered default: the screen's own choice wins at once (commands read it synchronously),
 * the stored preference applies until then (default-until-edited), and a failed write keeps the choice for this
 * screen only. Shared by auto-advance (#22) and "Swap axes" (#23), so the pattern is written and tested once.
 */
internal class RememberedToggle(
    private val scope: CoroutineScope,
    remembered: Flow<Boolean>,
    default: Boolean,
    private val remember: suspend (Boolean) -> Option<Unit>,
) {
    /** null = untouched on this screen. */
    private val override = MutableStateFlow<Boolean?>(null)
    private val preference: StateFlow<Boolean> = remembered.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), default)

    val value: Flow<Boolean> = combine(override, preference) { chosen, stored -> chosen ?: stored }

    fun current(): Boolean = override.value ?: preference.value

    fun set(enabled: Boolean) {
        override.value = enabled
        scope.launch { remember(enabled) }
    }
}
