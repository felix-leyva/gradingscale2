package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassCreator
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.details
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.mia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassError
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ClassUIModelTest {
    private val detailsFlows = mutableMapOf<String, Flow<ClassDetails?>>("9b" to MutableStateFlow(details()))
    private val subscriptions = mutableListOf<String>()
    private val renames = mutableListOf<Pair<String, String>>()
    private var renameResult: Option<Unit> = Some(Unit)
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private var addResult: Option<AddedClassMembers> = Some(AddedClassMembers("9b", persistentListOf("x"), persistentListOf()))
    private var addGate: CompletableDeferred<Unit>? = null
    private val addGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val removals = mutableListOf<Pair<String, String>>()
    private val archiveCalls = mutableListOf<Pair<String, Boolean>>()
    private val archiveGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val deletions = mutableListOf<String>()
    private var deleteGate: CompletableDeferred<Unit>? = null
    private var deleteResult: Either<DeleteClassError, SchoolClass> = nineB.right()
    private val creations = mutableListOf<Pair<String, String?>>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private val events = mutableListOf<ClassUIEvent>()
    private val states = mutableListOf<ClassUIState>()

    private val nineBDetails get() = detailsFlows.getValue("9b") as MutableStateFlow<ClassDetails?>

    private fun TestScope.createSut(load: String? = "9b"): ClassUIModelImpl {
        val showTextSnackbar = snackbars.recorder()
        val sut = ClassUIModelImpl(
            scope = backgroundScope,
            getClass = { id -> (detailsFlows[id] ?: MutableStateFlow(null)).onStart { subscriptions += id } },
            getStudents = { MutableStateFlow(students()) },
            getClasses = { MutableStateFlow(summaries()) },
            renameClass = { id, name ->
                renames += id to name
                renameResult
            },
            memberActions = ClassMemberActions(
                addClassMembers = { classId, ids, names ->
                    (addGates[classId] ?: addGate)?.await()
                    adds += Triple(classId, ids.toList(), names.toList())
                    addResult
                },
                undoAddClassMembers = { Some(Unit) },
                removeClassMember = { classId, studentId ->
                    removals += classId to studentId
                    Some(RemovedClassMember(classId, mia))
                },
                restoreClassMember = { Some(Unit) },
                showTextSnackbar = showTextSnackbar,
                texts = FakeClassesTexts,
            ),
            lifecycleActions = ClassLifecycleActions(
                setClassArchived = { id, archived ->
                    archiveGates[id]?.await()
                    archiveCalls += id to archived
                    Some(Unit)
                },
                deleteClass = { id ->
                    deleteGate?.await()
                    deletions += id
                    deleteResult
                },
                restoreClass = { Some(Unit) },
                showTextSnackbar = showTextSnackbar,
                texts = FakeClassesTexts,
            ),
            classCreator = ClassCreator(
                createClass = { name, copyFrom ->
                    creations += name to copyFrom
                    Some("10b")
                },
                deleteClass = { SchoolClass(it, "").right() },
                showTextSnackbar = showTextSnackbar,
                texts = FakeClassesTexts,
            ),
        )
        backgroundScope.launch { sut.uiState.collect { states += it } }
        backgroundScope.launch { sut.eventFlow().collect { events += it } }
        load?.let { sut.sendCommand(ClassCommand.Load(it)) }
        runCurrent()
        return sut
    }

    private fun TestScope.send(sut: ClassUIModelImpl, vararg commands: ClassCommand) {
        commands.forEach { sut.sendCommand(it) }
        runCurrent()
    }

    @Test
    fun load_mapsDetails_thenMissing() = runTest {
        val sut = createSut()
        assertEquals("9b", sut.uiState.value.name)
        assertEquals(listOf("jonas", "mia"), sut.uiState.value.members.map { it.studentId })

        nineBDetails.value = null
        runCurrent()
        assertTrue(sut.uiState.value.isMissing)
    }

    @Test
    fun load_sameIdTwice_oneSubscription() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.Load("9b"))
        assertEquals(listOf("9b"), subscriptions)
    }

    @Test
    fun load_otherId_resetsDraftAndQuery() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        val sut = createSut()
        send(sut, ClassCommand.EditName("9bx"), ClassCommand.QuickAddQueryChanged("So"))
        send(sut, ClassCommand.Load("club"))

        assertEquals("Spanish club", sut.uiState.value.name)
        assertEquals("", sut.uiState.value.quickAdd.query)
    }

    @Test
    fun load_otherId_neverShowsPreviousClass() = runTest {
        val gated9a = MutableSharedFlow<ClassDetails?>()
        detailsFlows["9a"] = gated9a
        val sut = createSut()
        val before = states.size
        send(sut, ClassCommand.Load("9a"))
        gated9a.emit(details(schoolClass = SchoolClass("9a", "9a")))
        runCurrent()

        val after = states.drop(before)
        assertTrue(after.all { it.isLoading || it.classId == "9a" }, "states after Load(9a): $after")
        assertEquals("9a", sut.uiState.value.name)
    }

    @Test
    fun editName_echoOfStoredName_noWrite() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9b"))
        assertTrue(renames.isEmpty())
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)

        send(sut, ClassCommand.EditName("9bx"), ClassCommand.EditName("9bx"))
        assertEquals(listOf("9b" to "9bx"), renames)
    }

    @Test
    fun editName_writesInOrder_showsDraftOverStoredName() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9"))
        send(sut, ClassCommand.EditName("9bx"))

        assertEquals(listOf("9b" to "9", "9b" to "9bx"), renames)
        assertEquals("9bx", sut.uiState.value.name)
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun editName_blank_isNameMissing_stillWritten() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName(""))

        assertTrue(sut.uiState.value.isNameMissing)
        assertEquals(listOf("9b" to ""), renames)
    }

    @Test
    fun editName_failure_failedStatus() = runTest {
        renameResult = None
        val sut = createSut()
        send(sut, ClassCommand.EditName("9c"))
        assertEquals(NameSaveStatus.Failed, sut.uiState.value.saveStatus)
    }

    @Test
    fun quickAdd_submit_existing_clearsQuery() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("sofia wolf"))
        assertEquals("sofia wolf", sut.uiState.value.quickAdd.query)
        send(sut, ClassCommand.QuickAddSubmit)

        assertEquals(listOf(Triple("9b", listOf("sofia"), emptyList<String>())), adds)
        assertEquals("", sut.uiState.value.quickAdd.query)
        assertEquals(listOf("memberAdded:Sofia Wolf:9b:false"), snackbars.texts)
    }

    @Test
    fun quickAdd_submit_new_trimmed() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("  So "), ClassCommand.QuickAddSubmit)

        assertEquals(listOf(Triple("9b", emptyList<String>(), listOf("So"))), adds)
        assertEquals(listOf("memberAdded:So:9b:true"), snackbars.texts)
    }

    @Test
    fun quickAdd_submit_alreadyInClassOrBlank_noCall_queryKept() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("JONAS WEBER"), ClassCommand.QuickAddSubmit)
        assertEquals("JONAS WEBER", sut.uiState.value.quickAdd.query)

        send(sut, ClassCommand.QuickAddQueryChanged("  "), ClassCommand.QuickAddSubmit)
        assertTrue(adds.isEmpty())
        assertEquals("  ", sut.uiState.value.quickAdd.query)
    }

    @Test
    fun quickAdd_submit_failure_keepsQuery() = runTest {
        addResult = None
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)

        assertEquals("So", sut.uiState.value.quickAdd.query)
        assertEquals(listOf("saveFailed"), snackbars.texts)
    }

    @Test
    fun quickAdd_suggestionAndNewRow_exactArguments() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.AddSuggestion("sofia"))
        send(sut, ClassCommand.QuickAddQueryChanged("Sofia Wolf"), ClassCommand.QuickAddNew)

        assertEquals(
            listOf(Triple("9b", listOf("sofia"), emptyList()), Triple("9b", emptyList<String>(), listOf("Sofia Wolf"))),
            adds,
        )
    }

    @Test
    fun quickAdd_newRowWhileBlocked_noCall() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("jonas weber"), ClassCommand.QuickAddNew)

        assertTrue(sut.uiState.value.quickAdd.isNewRowBlocked)
        assertTrue(adds.isEmpty())
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun quickAdd_whileAdding_furtherAddsIgnored() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddSubmit, ClassCommand.QuickAddNew, ClassCommand.AddSuggestion("sofia"))

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(Triple("9b", emptyList<String>(), listOf("So"))), adds)
        assertEquals("", sut.uiState.value.quickAdd.query)

        send(sut, ClassCommand.AddSuggestion("sofia"))
        assertEquals(2, adds.size)
    }

    @Test
    fun quickAdd_queryChangedWhileAdding_newTextKept() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"))

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(Triple("9b", emptyList<String>(), listOf("So"))), adds)
        assertEquals("Ben", sut.uiState.value.quickAdd.query)

        send(sut, ClassCommand.QuickAddSubmit)
        assertEquals(Triple("9b", emptyList<String>(), listOf("Ben")), adds.last())
    }

    @Test
    fun quickAdd_loadOtherClassWhileAdding_newClassQueryAndFlagUntouched() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        val nineBGate = CompletableDeferred<Unit>().also { addGates["9b"] = it }
        val clubGate = CompletableDeferred<Unit>().also { addGates["club"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.Load("club"))
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)

        nineBGate.complete(Unit)
        runCurrent()
        assertEquals("Ben", sut.uiState.value.quickAdd.query)
        // club's add is still running: 9b's completion did not reset club's isAdding, so this second Enter is ignored.
        send(sut, ClassCommand.QuickAddSubmit)
        assertEquals(listOf("9b"), adds.map { it.first })

        clubGate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b", "club"), adds.map { it.first })
        assertEquals("", sut.uiState.value.quickAdd.query)
    }

    @Test
    fun remove_usedClass_keepsGradesText_unknownIdIgnored() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.RemoveMember("lena"), ClassCommand.RemoveMember("mia"))

        assertEquals(listOf("9b" to "mia"), removals)
        assertEquals(listOf("memberRemoved:Mia Koch:9b:true"), snackbars.texts)
    }

    @Test
    fun remove_usesStoredMemberAddedElsewhere() = runTest {
        val sut = createSut()
        val withLena = nineB.copy(studentIds = persistentListOf("jonas", "mia", "lena"))
        nineBDetails.value = details(schoolClass = withLena, evaluations = emptyList())
        runCurrent()
        send(sut, ClassCommand.RemoveMember("lena"))

        assertEquals(listOf("9b" to "lena"), removals)
        assertEquals(listOf("memberRemoved:Lena Hoffmann:9b:false"), snackbars.texts)
    }

    @Test
    fun archive_closes_restore_doesNot() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.SetArchived(true))
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed(ClassUIEvent.CloseReason.Archived)), events)

        send(sut, ClassCommand.SetArchived(false))
        assertEquals(listOf("9b" to true, "9b" to false), archiveCalls)
        assertEquals(1, events.size)
        assertEquals(listOf("classArchived:9b", "classRestored:9b"), snackbars.texts)
    }

    @Test
    fun archive_usesDraftNameInSnackbar() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9bx"), ClassCommand.SetArchived(true))
        assertEquals(listOf("classArchived:9bx"), snackbars.texts)
    }

    @Test
    fun delete_whileUsed_noCall() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.Delete)
        assertTrue(deletions.isEmpty())
    }

    @Test
    fun delete_unused_closes_doubleDeleteOneCall() = runTest {
        nineBDetails.value = details(evaluations = emptyList())
        val gate = CompletableDeferred<Unit>().also { deleteGate = it }
        val sut = createSut()
        send(sut, ClassCommand.Delete)
        assertTrue(sut.uiState.value.isBusy)
        send(sut, ClassCommand.Delete)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b"), deletions)
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed(ClassUIEvent.CloseReason.Deleted)), events)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun delete_left_failureSnackbar_busyReset() = runTest {
        nineBDetails.value = details(evaluations = emptyList())
        deleteResult = Either.Left(DeleteClassError.UsedByEvaluations(2))
        val sut = createSut()
        send(sut, ClassCommand.Delete)

        assertEquals(listOf("deleteClassFailed"), snackbars.texts)
        assertTrue(events.isEmpty())
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun delete_finishingAfterClassSwitch_noClosed_newClassBusyKept() = runTest {
        nineBDetails.value = details(evaluations = emptyList())
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        val nineBDeleteGate = CompletableDeferred<Unit>().also { deleteGate = it }
        val clubArchiveGate = CompletableDeferred<Unit>().also { archiveGates["club"] = it }
        val sut = createSut()
        send(sut, ClassCommand.Delete)
        send(sut, ClassCommand.Load("club"))
        assertFalse(sut.uiState.value.isBusy)
        send(sut, ClassCommand.SetArchived(true))
        assertTrue(sut.uiState.value.isBusy)

        nineBDeleteGate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b"), deletions)
        assertTrue(events.isEmpty(), "9b's Closed must not close club: $events")
        assertTrue(sut.uiState.value.isBusy)

        clubArchiveGate.complete(Unit)
        runCurrent()
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed(ClassUIEvent.CloseReason.Archived)), events)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun copyFromClass_emitsClassCreated() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.CreateClass("10b", "9b"))

        assertEquals(listOf<Pair<String, String?>>("10b" to "9b"), creations)
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.ClassCreated("10b")), events)
        assertEquals(listOf("classCreated:10b:9b:2"), snackbars.texts)
    }
}
