package de.felixlf.gradingscale2.features.import.shared

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner

/** What a screen needs from the app around it, with the system's Back. */
internal class TestScreenHost : LifecycleOwner, ViewModelStoreOwner, NavigationEventDispatcherOwner {
    private val backInput = DirectNavigationEventInput()

    /** Back that no screen takes: the system leaves the app. */
    var leftAppCount = 0
        private set

    @Suppress("VisibleForTests")
    override val lifecycle: LifecycleRegistry =
        LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val viewModelStore = ViewModelStore()
    override val navigationEventDispatcher = NavigationEventDispatcher { leftAppCount++ }.apply { addInput(backInput) }

    fun pressBack() = backInput.backCompleted()
}
