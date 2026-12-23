package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.koinApplication

/**
 * One run of the app: its own Koin graph, its own ViewModels, and only what the previous run saved. A new instance with
 * [saveState] of the old one is what Android does after it ended the process.
 */
internal class NavTestProcess(
    modules: List<Module>,
    savedState: Map<String, List<Any?>>? = null,
) : SavedStateRegistryOwner, ViewModelStoreOwner {
    @Suppress("VisibleForTests")
    override val lifecycle: LifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    private val savedStateController = SavedStateRegistryController.create(this).apply { performRestore(null) }
    override val savedStateRegistry = savedStateController.savedStateRegistry
    override val viewModelStore = ViewModelStore()
    val saveableStateRegistry = SaveableStateRegistry(restoredValues = savedState, canBeSaved = { true })

    /** loadModules, not modules(): the compiler plugin would ask for fakes of the whole app. */
    val koin: KoinApplication = koinApplication().apply { koin.loadModules(modules) }

    init {
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    fun saveState(): Map<String, List<Any?>> = saveableStateRegistry.performSave()

    fun end() {
        viewModelStore.clear()
        koin.close()
    }
}
