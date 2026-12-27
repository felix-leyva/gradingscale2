package de.felixlf.gradingscale2.synchost

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/** A window that the system shows, hides and destroys. */
internal class TestWindow : LifecycleOwner {
    @Suppress("VisibleForTests")
    override val lifecycle: LifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    var isComposed by mutableStateOf(true)

    init {
        lifecycle.currentState = Lifecycle.State.CREATED
    }

    fun show() {
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    fun hide() {
        lifecycle.currentState = Lifecycle.State.CREATED
    }
}
