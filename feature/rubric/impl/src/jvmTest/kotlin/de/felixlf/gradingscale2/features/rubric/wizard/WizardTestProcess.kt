package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.rubric.di.rubricFeatureModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * One run of the app: its own Koin graph (the real rubric module), its own ViewModels, and only what the previous run
 * saved. A new instance with [saveState] of the old one is what Android does after it ended the process.
 */
internal class WizardTestProcess(
    savedState: Map<String, List<Any?>>?,
    upsertRubric: UpsertRubricUseCase,
) : SavedStateRegistryOwner, ViewModelStoreOwner {
    @Suppress("VisibleForTests")
    override val lifecycle: LifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    private val controller = SavedStateRegistryController.create(this).apply { performRestore(null) }
    override val savedStateRegistry = controller.savedStateRegistry
    override val viewModelStore = ViewModelStore()
    val saveableStateRegistry = SaveableStateRegistry(restoredValues = savedState, canBeSaved = { true })

    /** loadModules, not modules(): the compiler plugin would ask for fakes of the whole app, the wizard needs only these. */
    val koin: KoinApplication = koinApplication().apply {
        koin.loadModules(
            listOf(
                rubricFeatureModule,
                module {
                    single { SnackbarHostState() }
                    single<DispatcherProvider> { TestDispatchers }
                    single<GetAllGradeScalesUseCase> { GetAllGradeScalesUseCase { flowOf(WizardTestFixtures.scales) } }
                    single<GetLastSelectedGradeScaleIdUseCase> { GetLastSelectedGradeScaleIdUseCase { null } }
                    single<UpsertRubricUseCase> { upsertRubric }
                    single<ShowSnackbarUseCase> { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
                },
            ),
        )
    }

    init {
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    fun saveState(): Map<String, List<Any?>> = saveableStateRegistry.performSave()

    fun end() {
        viewModelStore.clear()
        koin.close()
    }

    private object TestDispatchers : DispatcherProvider {
        override val main = Dispatchers.Main
        override val immediate = Dispatchers.Main.immediate
        override val io = Dispatchers.Main
    }
}
