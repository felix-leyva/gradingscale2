package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hidden until a window says that it is shown. Every window tells about itself, on the main thread. They are counted, because
 * of two Android Activities the new one is shown before the old one is hidden.
 */
internal class AppVisibilityState(override val runsWhileHidden: Boolean) : AppVisibility {
    private var shownWindows = 0
    private val mutableIsVisible = MutableStateFlow(false)
    override val isVisible: StateFlow<Boolean> = mutableIsVisible.asStateFlow()

    fun onWindowShown() = setShownWindows(shownWindows + 1)

    fun onWindowHidden() = setShownWindows(shownWindows - 1)

    private fun setShownWindows(count: Int) {
        shownWindows = count
        mutableIsVisible.value = count > 0
    }
}
