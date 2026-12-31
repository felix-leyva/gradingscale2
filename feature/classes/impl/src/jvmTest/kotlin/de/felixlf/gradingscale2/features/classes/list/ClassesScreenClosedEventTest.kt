package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIEvent
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIModel
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesCommand
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIEvent
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIModel
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIModel
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassViewModel
import de.felixlf.gradingscale2.features.classes.students.AllStudentsViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The way of a "class closed" event from the desktop pane to the list. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ClassesScreenClosedEventTest {
    private val listCommands = mutableListOf<ClassesCommand>()

    private val listModel = object : ClassesUIModel {
        override val scope = CoroutineScope(SupervisorJob())
        override val events = Channel<ClassesUIEvent>(Channel.BUFFERED)
        override val uiState: StateFlow<ClassesUIState> =
            MutableStateFlow(ClassesPreviewData.classes.copy(selection = ClassesSelection.Class("9b")))

        override fun sendCommand(command: ClassesCommand) {
            listCommands += command
        }
    }

    private val classModel = object : ClassUIModel {
        override val scope = CoroutineScope(SupervisorJob())
        override val events = Channel<ClassUIEvent>(Channel.BUFFERED)
        override val uiState: StateFlow<ClassUIState> = MutableStateFlow(ClassesPreviewData.classNineB)

        override fun sendCommand(command: ClassCommand) = Unit
    }

    private val studentModel = object : AllStudentsUIModel {
        override val scope = CoroutineScope(SupervisorJob())
        override val uiState: StateFlow<AllStudentsUIState> = MutableStateFlow(AllStudentsUIState.Loading)

        override fun sendCommand(command: AllStudentsCommand) = Unit
    }

    /** This module has no Main dispatcher on the JVM, and events are collected on Main. */
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun ComposeUiTest.showScreen() {
        val koin = koinApplication {
            modules(
                module {
                    single { SnackbarHostState() }
                    viewModel { ClassViewModel(classModel) }
                    viewModel { AllStudentsViewModel(studentModel) }
                },
            )
        }
        val viewModel = ClassesViewModel(listModel)
        setContent {
            KoinIsolatedContext(koin) {
                AppTheme {
                    ClassesScreen(
                        onOpenClass = {},
                        onOpenAllStudents = {},
                        onOpenEvaluation = {},
                        exportWindow = { _, _ -> },
                        viewModel = viewModel,
                    )
                }
            }
        }
        waitForIdle()
    }

    /** 9a was archived just before the teacher left the pane; the event is delivered when the pane shows 9b. */
    @Test
    fun `a late closed event names the closed class, not the open one`() = runComposeUiTest {
        classModel.events.trySend(ClassUIEvent.Closed("9a"))
        showScreen()
        assertEquals(listOf<ClassesCommand>(ClassesCommand.SelectNextActive(excludingClassId = "9a")), listCommands)
    }
}
