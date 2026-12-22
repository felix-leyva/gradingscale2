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
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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

    private fun TestScope.createSut(keepSubscribed: Boolean = true): ClassesUIModelImpl {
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
        if (keepSubscribed) backgroundScope.launch { sut.uiState.collect {} }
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

        sut.sendCommand(ClassesCommand.Select(ClassesSelection.Class("9b")))
        sut.sendCommand(ClassesCommand.SelectNextActive(excludingClassId = "9b"))
        runCurrent()
        assertEquals(ClassesSelection.Class("club"), sut.uiState.value.selection)
    }

    /** The first active class is open without a choice of the user: closing it still moves on, and an Undo stays there. */
    @Test
    fun selectNextActive_nothingChosenYet_selectsTheNextClass() = runTest {
        val sut = createSut()
        sut.sendCommand(ClassesCommand.SelectNextActive(excludingClassId = "9b"))
        runCurrent()
        assertEquals(ClassesSelection.Class("club"), sut.uiState.value.selection)
    }

    @Test
    fun lateClosed_ofOtherClass_isIgnored() = runTest {
        val sut = createSut()
        listOf(ClassesSelection.Class("club"), ClassesSelection.Class("8b"), ClassesSelection.AllStudents).forEach { chosen ->
            sut.sendCommand(ClassesCommand.Select(chosen))
            sut.sendCommand(ClassesCommand.SelectNextActive(excludingClassId = "9b"))
            runCurrent()
            assertEquals(chosen, sut.uiState.value.selection)
        }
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

    @Test
    fun create_withoutAnnounce_eventButNoSnackbar() = runTest {
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", null, announce = false))
        runCurrent()

        assertEquals(listOf<ClassesUIEvent>(ClassesUIEvent.ClassCreated("10b")), events)
        assertTrue(snackbars.isEmpty())
    }

    /** NewClassWindow relies on it: once isCreating is false, the event was delivered or waits in the channel. */
    @Test
    fun create_sendsEvent_beforeIsCreatingEnds() = runTest {
        val gate = CompletableDeferred<Unit>().also { createGate = it }
        val sut = createSut()
        sut.sendCommand(ClassesCommand.CreateClass("10b", null, announce = false))
        runCurrent()
        assertTrue(sut.uiState.value.isCreating)
        val eventsWhenDone = backgroundScope.async {
            sut.uiState.first { !it.isCreating }
            events.size
        }

        gate.complete(Unit)
        runCurrent()
        assertEquals(1, eventsWhenDone.await())
    }

    /** A window over the list must survive an app switch of more than the 5 s stop timeout: no Loading in between. */
    @Test
    fun uiState_resubscribedAfterLongBackground_startsWithTheLastState() = runTest {
        val sut = createSut(keepSubscribed = false)
        val firstVisit = backgroundScope.launch { sut.uiState.collect {} }
        runCurrent()
        val shown = sut.uiState.value
        assertFalse(shown.isLoading)
        firstVisit.cancel()
        advanceTimeBy(11_000)
        runCurrent()

        val seenAgain = mutableListOf<ClassesUIState>()
        backgroundScope.launch { sut.uiState.collect { seenAgain += it } }
        runCurrent()
        assertEquals(listOf(shown), seenAgain)
    }
}
