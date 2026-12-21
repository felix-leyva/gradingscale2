package de.felixlf.gradingscale2.entities.features.classes.list

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ClassesUIModelTest {
    private val storedClasses = MutableStateFlow<ImmutableList<ClassSummary>>(summaries())
    private val creations = mutableListOf<Pair<String, String?>>()
    private var createResult: Option<String> = Some("10b")
    private var createGate: CompletableDeferred<Unit>? = null
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private val events = mutableListOf<ClassesUIEvent>()

    private fun TestScope.createSut(): ClassesUIModelImpl {
        val creator = ClassCreator(
            createClass = { name, copyFrom ->
                createGate?.await()
                creations += name to copyFrom
                createResult
            },
            deleteClass = { SchoolClass(it, "").right() },
            showTextSnackbar = snackbars.recorder(),
            texts = FakeClassesTexts,
        )
        val sut = ClassesUIModelImpl(
            scope = backgroundScope,
            getClasses = { storedClasses },
            getStudents = { MutableStateFlow(students()) },
            classCreator = creator,
        )
        backgroundScope.launch { sut.uiState.collect {} }
        backgroundScope.launch { sut.eventFlow().collect { events += it } }
        runCurrent()
        return sut
    }

    @Test
    fun list_loads_andSelectsFirstActive() = runTest {
        val sut = createSut()

        val state = sut.uiState.value
        assertFalse(state.isLoading)
        assertEquals(listOf("9b", "club"), state.activeClasses.map { it.classId })
        assertEquals(ClassesSelection.Class("9b"), state.selection)
    }

    @Test
    fun select_andSelectNextActive() = runTest {
        val sut = createSut()
        sut.sendCommand(ClassesCommand.Select(ClassesSelection.AllStudents))
        runCurrent()
        assertEquals(ClassesSelection.AllStudents, sut.uiState.value.selection)

        sut.sendCommand(ClassesCommand.SelectNextActive(excludingClassId = "9b"))
        runCurrent()
        assertEquals(ClassesSelection.Class("club"), sut.uiState.value.selection)
    }

    @Test
    fun create_empty_snackbarEventAndSelection() = runTest {
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", null))
        runCurrent()
        storedClasses.value = (summaries() + ClassesTestFixtures.summary(SchoolClass("10b", "10b"))).sortedBy {
            it.schoolClass.name
        }.toImmutableList()
        runCurrent()

        assertEquals(listOf<Pair<String, String?>>("10b" to null), creations)
        assertEquals(listOf("classCreated:10b:-"), snackbars.texts)
        assertEquals(listOf<ClassesUIEvent>(ClassesUIEvent.ClassCreated("10b")), events)
        assertEquals(ClassesSelection.Class("10b"), sut.uiState.value.selection)
        assertFalse(sut.uiState.value.isCreating)
    }

    @Test
    fun create_copy_namesSource() = runTest {
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", "9b"))
        runCurrent()

        assertEquals(listOf<Pair<String, String?>>("10b" to "9b"), creations)
        assertEquals(listOf("classCreated:10b:9b:2"), snackbars.texts)
    }

    @Test
    fun create_doubleCommandWhileCreating_oneCall() = runTest {
        val gate = CompletableDeferred<Unit>().also { createGate = it }
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", null))
        runCurrent()
        assertTrue(sut.uiState.value.isCreating)
        sut.sendCommand(ClassesCommand.CreateClass("10b", null))

        gate.complete(Unit)
        runCurrent()
        assertEquals(1, creations.size)
        assertFalse(sut.uiState.value.isCreating)
    }

    @Test
    fun create_failure_noEvent_selectionUnchanged() = runTest {
        createResult = None
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", null))
        runCurrent()

        assertEquals(listOf("createFailed"), snackbars.texts)
        assertTrue(events.isEmpty())
        assertFalse(sut.uiState.value.isCreating)
        assertEquals(ClassesSelection.Class("9b"), sut.uiState.value.selection)
    }
}
