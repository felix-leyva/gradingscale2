package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import arrow.core.None
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentError
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.classes.di.classesFeatureModule
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.resolveString
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

private const val SAVE_FAILED = "Couldn't save the change. Try again."

/** The All students screen with the real module of the feature: a snackbar must be seen while the student sheet is open. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class StudentSheetSnackbarTest {
    private val snackbarHostState = SnackbarHostState()
    private val appScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    private val screen = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private val details = StudentDetails(
        student = ClassesTestFixtures.mia,
        classes = persistentListOf(ClassRef("9b", "9b", archived = false)),
        evaluations = persistentListOf(),
    )

    private val koin = koinApplication().apply {
        koin.loadModules(
            listOf(
                classesFeatureModule,
                module {
                    single { snackbarHostState }
                    single<DispatcherProvider> {
                        object : DispatcherProvider {
                            override val main = Dispatchers.Main
                            override val immediate = Dispatchers.Main.immediate
                            override val io = Dispatchers.Main
                        }
                    }
                    single {
                        ShowTextSnackbarUseCase { message, _ ->
                            appScope.launch { snackbarHostState.showSnackbar(message.resolveString()) }
                        }
                    }
                    single { GetStudentsUseCase { flowOf(ClassesTestFixtures.students()) } }
                    single { GetClassesUseCase { flowOf(ClassesTestFixtures.summaries()) } }
                    single<GetResultRoundingUseCase> { GetResultRoundingUseCase { flowOf(CalculationStrategies.defaultRounding) } }
                    single { GetStudentDetailsUseCase { flowOf(details) } }
                    single { RemoveClassMemberUseCase { _, _ -> RemoveClassMemberError.Failed.left() } }
                    single { RestoreClassMemberUseCase { None } }
                    single { AddClassMembersUseCase { _, _, _ -> None } }
                    single { UndoAddClassMembersUseCase { None } }
                    single { RenameStudentUseCase { _, _ -> Some(Unit) } }
                    single { DeleteStudentUseCase { _, _ -> DeleteStudentError.NotFound.left() } }
                    single { RestoreStudentUseCase { None } }
                },
            ),
        )
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        screen.viewModelStore.clear()
        appScope.cancel()
        koin.close()
        Dispatchers.resetMain()
    }

    @Composable
    private fun Content() = KoinIsolatedContext(koin) {
        AppTheme {
            CompositionLocalProvider(LocalViewModelStoreOwner provides screen) { AllStudentsScreen(onBack = {}) }
        }
    }

    private fun runPhone(block: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 390, height = 800) {
        setContent { Content() }
        waitForIdle()
        block()
    }

    @Test
    fun `A failed removal is said once, inside the open student sheet`() = runPhone {
        onNodeWithText("Mia Koch").performClick()
        waitForIdle()

        onNodeWithContentDescription("Remove Mia Koch from 9b").performClick()
        waitForIdle()

        onAllNodesWithText(SAVE_FAILED).assertCountEquals(1)
        onNode(hasText(SAVE_FAILED) and hasAnyAncestor(isDialog())).assertIsDisplayed()
    }

    @Test
    fun `The screen shows the snackbar again when no sheet is open`() = runPhone {
        appScope.launch { snackbarHostState.showSnackbar(SAVE_FAILED) }
        waitForIdle()

        onAllNodesWithText(SAVE_FAILED).assertCountEquals(1)
        onNodeWithText(SAVE_FAILED).assertIsDisplayed()
    }
}
