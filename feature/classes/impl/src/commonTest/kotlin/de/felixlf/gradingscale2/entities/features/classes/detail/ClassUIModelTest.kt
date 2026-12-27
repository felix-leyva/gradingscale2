package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ClassUIModelTest {
    private val detailsFlows = mutableMapOf<String, Flow<ClassDetails?>>("9b" to MutableStateFlow(details()))
    private val subscriptions = mutableListOf<String>()
    private val renames = mutableListOf<Pair<String, String>>()
    private val renameGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private var renameResult: Option<Unit> = Some(Unit)
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private var addResult: Option<AddedClassMembers> = Some(AddedClassMembers("9b", persistentListOf("x"), persistentListOf()))
    private var addGate: CompletableDeferred<Unit>? = null
    private val addGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val nameGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private val failingNames = mutableSetOf<String>()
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

    private fun TestScope.createSut(
        load: String? = "9b",
        collect: Boolean = true,
        collectEvents: Boolean = true,
        scope: CoroutineScope = backgroundScope,
    ): ClassUIModelImpl {
        val showTextSnackbar = snackbars.recorder()
        val sut = ClassUIModelImpl(
            scope = scope,
            getClass = { id -> (detailsFlows[id] ?: MutableStateFlow(null)).onStart { subscriptions += id } },
            getStudents = { MutableStateFlow(students()) },
            getClasses = { MutableStateFlow(summaries()) },
            renameClass = { id, name ->
                renameGates[name]?.await()
                renames += id to name
                renameResult
            },
            memberActions = ClassMemberActions(
                addClassMembers = { classId, ids, names ->
                    (names.firstOrNull()?.let(nameGates::get) ?: addGates[classId] ?: addGate)?.await()
                    adds += Triple(classId, ids.toList(), names.toList())
                    if (names.firstOrNull() in failingNames) None else addResult
                },
                undoAddClassMembers = { Some(Unit) },
                removeClassMember = { classId, studentId ->
                    removals += classId to studentId
                    RemovedClassMember(classId, mia).right()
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
        if (collect) backgroundScope.launch { sut.uiState.collect { states += it } }
        if (collectEvents) backgroundScope.launch { sut.eventFlow().collect { events += it } }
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
        assertEquals(1, sut.uiState.value.quickAdd.clearCount)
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
        assertEquals(0, sut.uiState.value.quickAdd.clearCount)
    }

    @Test
    fun quickAdd_submit_clearsQueryBeforeTheWriteEnds() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)

        assertTrue(adds.isEmpty())
        assertEquals("", sut.uiState.value.quickAdd.query)
        assertEquals(1, sut.uiState.value.quickAdd.clearCount)
    }

    @Test
    fun quickAdd_submit_failure_putsQueryBack_andTheNameCanBeAddedAgain() = runTest {
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("  So "), ClassCommand.QuickAddSubmit)
        assertEquals("", sut.uiState.value.quickAdd.query)

        gate.complete(Unit)
        runCurrent()
        assertEquals("  So ", sut.uiState.value.quickAdd.query)
        assertEquals(listOf("namesNotAdded:So:9b"), snackbars.texts)
        assertNull(snackbars.single().onUndo)

        send(sut, ClassCommand.QuickAddSubmit)
        assertEquals(listOf(listOf("So"), listOf("So")), adds.map { it.third })
    }

    @Test
    fun quickAdd_failureWithNewerText_newerTextKept() = runTest {
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Be"))

        gate.complete(Unit)
        runCurrent()
        assertEquals("Be", sut.uiState.value.quickAdd.query)
        assertEquals(listOf("namesNotAdded:So:9b"), snackbars.texts)
    }

    @Test
    fun quickAdd_twoQueuedAddsFail_oneSnackbarNamingBothAfterTheLast() = runTest {
        addResult = None
        val soGate = CompletableDeferred<Unit>().also { nameGates["So"] = it }
        val benGate = CompletableDeferred<Unit>().also { nameGates["Ben"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)

        soGate.complete(Unit)
        runCurrent()
        assertTrue(snackbars.isEmpty(), "Reported before the last write ended: ${snackbars.texts}")

        benGate.complete(Unit)
        runCurrent()
        assertEquals(listOf("namesNotAdded:So|Ben:9b"), snackbars.texts)
        assertEquals("So", sut.uiState.value.quickAdd.query)

        // Reported names are forgotten: the next failure names only itself.
        send(sut, ClassCommand.QuickAddQueryChanged("Ole"), ClassCommand.QuickAddSubmit)
        assertEquals("namesNotAdded:Ole:9b", snackbars.texts.last())
    }

    @Test
    fun quickAdd_firstFailsSecondSucceeds_failureShownLast() = runTest {
        failingNames += "So"
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("memberAdded:Ben:9b:true", "namesNotAdded:So:9b"), snackbars.texts)
    }

    @Test
    fun quickAdd_retrySucceedsWhileAnotherWritePends_retriedNameNotReported() = runTest {
        failingNames += "So"
        val soGate = CompletableDeferred<Unit>().also { nameGates["So"] = it }
        val benGate = CompletableDeferred<Unit>().also { nameGates["Ben"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)
        soGate.complete(Unit)
        runCurrent()

        // So is back in the field: Enter retries it while Ben is still being written.
        failingNames -= "So"
        send(sut, ClassCommand.QuickAddSubmit)
        benGate.complete(Unit)
        runCurrent()
        assertEquals(listOf("memberAdded:Ben:9b:true", "memberAdded:So:9b:true"), snackbars.texts)
    }

    @Test
    fun quickAdd_failuresOfTwoClasses_reportedPerClass() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.Load("club"))
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.Load("9b"))
        send(sut, ClassCommand.QuickAddQueryChanged("Ole"), ClassCommand.QuickAddSubmit)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("namesNotAdded:Ben:Spanish club", "namesNotAdded:So|Ole:9b"), snackbars.texts)
    }

    @Test
    fun quickAdd_failedSuggestion_putsTheTypedQueryBack() = runTest {
        addResult = None
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.AddSuggestion("sofia"))

        assertEquals("So", sut.uiState.value.quickAdd.query)
        assertEquals(1, sut.uiState.value.quickAdd.clearCount)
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
    fun quickAdd_secondNameWhileSaving_writtenAfterTheFirst() = runTest {
        val soGate = CompletableDeferred<Unit>().also { nameGates["So"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)
        assertEquals("", sut.uiState.value.quickAdd.query)
        assertEquals(2, sut.uiState.value.quickAdd.clearCount)
        assertTrue(adds.isEmpty(), "Ben must wait for So: $adds")

        soGate.complete(Unit)
        runCurrent()
        assertEquals(listOf(listOf("So"), listOf("Ben")), adds.map { it.third })
    }

    @Test
    fun quickAdd_sameNameWhileSaving_inAnyCase_addedOnce() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged(" sO "), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddNew)
        // Not accepted, so the typed text stays.
        assertEquals(" sO ", sut.uiState.value.quickAdd.query)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(listOf("Ben"), listOf("So")), adds.map { it.third })

        // The write is over: the name is no longer held back.
        send(sut, ClassCommand.QuickAddSubmit)
        assertEquals(listOf(listOf("Ben"), listOf("So"), listOf("sO")), adds.map { it.third })
    }

    @Test
    fun quickAdd_suggestionWhileSaving_otherNameAdded_sameNameNot() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.AddSuggestion("sofia"), ClassCommand.AddSuggestion("sofia"))
        send(sut, ClassCommand.QuickAddQueryChanged("SOFIA WOLF"), ClassCommand.QuickAddSubmit)

        gate.complete(Unit)
        runCurrent()
        assertEquals(
            listOf(Triple("9b", emptyList(), listOf("So")), Triple("9b", listOf("sofia"), emptyList<String>())),
            adds,
        )
    }

    @Test
    fun quickAdd_loadOtherClassWhileQueued_bothWritten_newClassUntouched() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGates["9b"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.Load("club"))

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b" to listOf("So"), "9b" to listOf("Ben")), adds.map { it.first to it.third })
        // 9b's failed names do not show up in club's field.
        assertEquals("", sut.uiState.value.quickAdd.query)
        assertEquals(0, sut.uiState.value.quickAdd.clearCount)
    }

    @Test
    fun quickAdd_sameNameInAnotherClassWhileSaving_added() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        val gate = CompletableDeferred<Unit>().also { addGates["9b"] = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.Load("club"))
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b", "club"), adds.map { it.first })
    }

    @Test
    fun quickAdd_uiModelClearedWhileSaving_acceptedNamesStillWritten() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val uiModelScope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext.job))
        val sut = createSut(scope = uiModelScope)
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)

        uiModelScope.cancel()
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(listOf("So"), listOf("Ben")), adds.map { it.third })
    }

    @Test
    fun quickAdd_uiModelClearedWhileSaving_failureStillReported() = runTest {
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val uiModelScope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext.job))
        val sut = createSut(scope = uiModelScope)
        send(sut, ClassCommand.QuickAddQueryChanged("So"), ClassCommand.QuickAddSubmit)
        send(sut, ClassCommand.QuickAddQueryChanged("Ben"), ClassCommand.QuickAddSubmit)

        uiModelScope.cancel()
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("namesNotAdded:So|Ben:9b"), snackbars.texts)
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
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed("9b", ClassUIEvent.CloseReason.Archived)), events)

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
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed("9b", ClassUIEvent.CloseReason.Deleted)), events)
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
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed("club", ClassUIEvent.CloseReason.Archived)), events)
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

    @Test
    fun addStudents_openClose_reopenKeepsDraft_loadOtherClassDropsIt() = runTest {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        val sut = createSut()
        assertNull(sut.uiState.value.addStudents)

        send(sut, ClassCommand.EditName("9bx"), ClassCommand.AddStudents(AddStudentsCommand.Open))
        assertEquals("9bx", sut.uiState.value.addStudents?.className)
        assertEquals(AddStudentsTab.TypeOrPaste, sut.uiState.value.addStudents?.tab)
        assertEquals(2, sut.uiState.value.addStudents?.memberCount)

        send(sut, ClassCommand.AddStudents(AddStudentsCommand.EditPaste("Sofia Wolf")), ClassCommand.AddStudents(AddStudentsCommand.Close))
        assertNull(sut.uiState.value.addStudents)
        send(sut, ClassCommand.AddStudents(AddStudentsCommand.Open))
        assertEquals("Sofia Wolf", sut.uiState.value.addStudents?.paste?.text)

        send(sut, ClassCommand.Load("club"))
        assertNull(sut.uiState.value.addStudents)
        send(sut, ClassCommand.AddStudents(AddStudentsCommand.Open))
        assertEquals("", sut.uiState.value.addStudents?.paste?.text)
    }

    @Test
    fun addStudents_whileLoading_ignored() = runTest {
        val sut = createSut(load = null)
        send(sut, ClassCommand.AddStudents(AddStudentsCommand.Open))
        send(sut, ClassCommand.Load("9b"))
        assertNull(sut.uiState.value.addStudents)
    }

    @Test
    fun addStudents_confirm_oneWrite_windowClosedByState_snackbar() = runTest {
        val sut = createSut()
        send(
            sut,
            ClassCommand.AddStudents(AddStudentsCommand.Open),
            ClassCommand.AddStudents(AddStudentsCommand.EditPaste("Nina Hartmann\nSofia Wolf\nJonas Weber")),
        )
        assertEquals(2, sut.uiState.value.addStudents?.addCount)

        send(sut, ClassCommand.AddStudents(AddStudentsCommand.Confirm))
        assertEquals(listOf(Triple("9b", listOf("sofia"), listOf("Nina Hartmann"))), adds)
        assertNull(sut.uiState.value.addStudents)
        assertEquals(listOf("studentsAdded:1:9b"), snackbars.texts)
    }

    @Test
    fun addStudents_resubscribeAfterStopTimeout_windowKeptWithDraft() = runTest {
        // Like the database: every (re)collection answers a little later, never synchronously.
        detailsFlows["9b"] = flow {
            delay(10)
            emit(details())
            awaitCancellation()
        }
        val sut = createSut(load = null, collect = false)
        val first = backgroundScope.launch { sut.uiState.collect { states += it } }
        sut.sendCommand(ClassCommand.Load("9b"))
        advanceTimeBy(100)
        send(
            sut,
            ClassCommand.AddStudents(AddStudentsCommand.Open),
            ClassCommand.AddStudents(AddStudentsCommand.EditPaste("Nina Hartmann")),
        )
        assertEquals("Nina Hartmann", sut.uiState.value.addStudents?.paste?.text)

        first.cancel()
        advanceTimeBy(20_000) // past both 5 s stop timeouts: the database flows are cancelled
        states.clear()
        backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(100)

        assertEquals(listOf("9b", "9b"), subscriptions)
        assertTrue(states.isNotEmpty())
        assertTrue(states.all { it.addStudents?.paste?.text == "Nina Hartmann" }, states.toString())
    }

    @Test
    fun resubscribe_classDeletedThenRestoredWhileNobodyCollects_noLoadingThenCurrentState() = runTest {
        val database = MutableStateFlow<ClassDetails?>(details())
        detailsFlows["9b"] = flow {
            delay(10) // like the database: every (re)collection answers a little later
            emitAll(database)
        }
        val sut = createSut(load = null, collect = false)
        sut.sendCommand(ClassCommand.Load("9b"))

        // Collects for a while, stops past both 5 s stop timeouts (the database flows are cancelled), then changes the
        // database while nobody collects. Returns what the next collection's first 100 ms saw.
        fun TestScope.collectThenChangeUnseen(change: () -> Unit): List<ClassUIState> {
            val from = states.size
            val collector = backgroundScope.launch { sut.uiState.collect { states += it } }
            advanceTimeBy(100)
            collector.cancel()
            advanceTimeBy(20_000)
            change()
            return states.drop(from)
        }
        collectThenChangeUnseen { database.value = null }
        val afterDelete = collectThenChangeUnseen { database.value = details() }
        val afterRestore = collectThenChangeUnseen { }

        assertTrue(afterDelete.none { it.isLoading }, "Found kept until the database answers: $afterDelete")
        assertTrue(afterDelete.last().isMissing, "deletion seen after resubscribe")
        assertTrue(afterRestore.none { it.isLoading }, "Missing kept until the database answers: $afterRestore")
        assertFalse(afterRestore.last().isMissing, "restore seen after resubscribe")
        assertEquals("9b", afterRestore.last().name)
        assertEquals(listOf("9b", "9b", "9b"), subscriptions)
    }

    /** 9b → club → 9b: the same id again, but a new visit. */
    private fun TestScope.leaveAndReturnTo9b(sut: ClassUIModelImpl) {
        detailsFlows["club"] = MutableStateFlow(details(schoolClass = summaries().first { it.schoolClass.id == "club" }.schoolClass))
        send(sut, ClassCommand.Load("club"))
        send(sut, ClassCommand.Load("9b"))
    }

    @Test
    fun loadABA_duringQuickAdd_addsOnce() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("Nina"), ClassCommand.QuickAddSubmit)
        leaveAndReturnTo9b(sut)
        // Nina is still being written: the new visit must not create her twice.
        send(sut, ClassCommand.QuickAddQueryChanged("nina"), ClassCommand.QuickAddSubmit)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(listOf("Nina")), adds.map { it.third })
        assertEquals("nina", sut.uiState.value.quickAdd.query)
    }

    @Test
    fun loadABA_failedAddOfTheEarlierVisit_notPutBack() = runTest {
        addResult = None
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(sut, ClassCommand.QuickAddQueryChanged("Nina"), ClassCommand.QuickAddSubmit)
        leaveAndReturnTo9b(sut)

        gate.complete(Unit)
        runCurrent()
        assertEquals("", sut.uiState.value.quickAdd.query)
    }

    @Test
    fun loadABA_duringAddStudents_keepsNewDraft() = runTest {
        val gate = CompletableDeferred<Unit>().also { addGate = it }
        val sut = createSut()
        send(
            sut,
            ClassCommand.AddStudents(AddStudentsCommand.Open),
            ClassCommand.AddStudents(AddStudentsCommand.EditPaste("Nina Hartmann")),
            ClassCommand.AddStudents(AddStudentsCommand.Confirm),
        )
        leaveAndReturnTo9b(sut)
        send(
            sut,
            ClassCommand.AddStudents(AddStudentsCommand.Open),
            ClassCommand.AddStudents(AddStudentsCommand.EditPaste("Ole Peters")),
        )

        gate.complete(Unit)
        runCurrent()
        assertEquals("Ole Peters", sut.uiState.value.addStudents?.paste?.text)
    }

    @Test
    fun loadABA_duringArchive_keepsBusy() = runTest {
        val firstGate = CompletableDeferred<Unit>().also { archiveGates["9b"] = it }
        val sut = createSut()
        send(sut, ClassCommand.SetArchived(true))
        leaveAndReturnTo9b(sut)
        val secondGate = CompletableDeferred<Unit>().also { archiveGates["9b"] = it }
        send(sut, ClassCommand.SetArchived(true))

        firstGate.complete(Unit)
        runCurrent()
        assertTrue(sut.uiState.value.isBusy)
        assertTrue(events.isEmpty(), "the archive of the previous visit must not close this one: $events")

        secondGate.complete(Unit)
        runCurrent()
        assertFalse(sut.uiState.value.isBusy)
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed("9b", ClassUIEvent.CloseReason.Archived)), events)
    }

    /** The pane left the screen before the archive was done: the event waits and has to say which class it is about. */
    @Test
    fun closed_deliveredLate_namesItsOwnClass() = runTest {
        val sut = createSut(collectEvents = false)
        send(sut, ClassCommand.SetArchived(true))
        send(sut, ClassCommand.Load("club"))
        backgroundScope.launch { sut.eventFlow().collect { events += it } }
        runCurrent()
        assertEquals(listOf<ClassUIEvent>(ClassUIEvent.Closed("9b", ClassUIEvent.CloseReason.Archived)), events)
    }

    @Test
    fun renameElsewhere_isShown() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9c"))
        nineBDetails.value = details(schoolClass = nineB.copy(name = "9c"))
        runCurrent()
        assertEquals("9c", sut.uiState.value.name)

        nineBDetails.value = details(schoolClass = nineB.copy(name = "9d"))
        runCurrent()
        assertEquals("9d", sut.uiState.value.name)
        // The old draft is gone for the commands too: typing it again is a real rename.
        send(sut, ClassCommand.EditName("9c"))
        assertEquals(listOf("9b" to "9c", "9b" to "9c"), renames)
    }

    /**
     * On the main-immediate dispatcher every state change is handled at once, in the middle of a command. The draft that
     * equals the stored name again is not saved yet, so a late answer to the write before it must not replace it.
     */
    @Test
    fun editName_backToTheStoredName_lateAnswerOfTheEarlierWrite_draftWins() = runTest {
        val sut = createSut(scope = backgroundScope + UnconfinedTestDispatcher(testScheduler))
        send(sut, ClassCommand.EditName("9bx"))
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)
        val gate = CompletableDeferred<Unit>().also { renameGates["9b"] = it }
        send(sut, ClassCommand.EditName("9b"))
        nineBDetails.value = details(schoolClass = nineB.copy(name = "9bx"))
        runCurrent()
        assertEquals("9b", sut.uiState.value.name)

        gate.complete(Unit)
        nineBDetails.value = details()
        runCurrent()
        assertEquals("9b", sut.uiState.value.name)
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    /** A letter typed and deleted again: both writes end before the database reports the first one. */
    @Test
    fun editName_typeAndDelete_lateReportOfTheFirstWrite_draftWins() = runTest {
        val gate = CompletableDeferred<Unit>().also { renameGates["9bx"] = it }
        val sut = createSut()
        send(sut, ClassCommand.EditName("9bx"))
        send(sut, ClassCommand.EditName("9b"))
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("9b" to "9bx", "9b" to "9b"), renames)
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)

        nineBDetails.value = details(schoolClass = nineB.copy(name = "9bx"))
        runCurrent()
        assertEquals("9b", sut.uiState.value.name, "the deleted letter came back")
    }

    /** Same, but the database only ever reports the last state, which looks like no change at all. */
    @Test
    fun renameElsewhere_afterTypeAndDelete_isShown() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9bx"))
        send(sut, ClassCommand.EditName("9b"))
        nineBDetails.value = details(schoolClass = nineB.copy(name = "9d"))
        runCurrent()
        assertEquals("9d", sut.uiState.value.name)
    }

    /** The other screen takes the rename back: the old name counts again as soon as the new one was reported. */
    @Test
    fun renameElsewhere_backToTheFirstName_isShown() = runTest {
        val sut = createSut()
        send(sut, ClassCommand.EditName("9c"))
        nineBDetails.value = details(schoolClass = nineB.copy(name = "9c"))
        runCurrent()
        nineBDetails.value = details()
        runCurrent()
        assertEquals("9b", sut.uiState.value.name)
    }

    /** The typed name is nowhere but in this field, so it stays until it is saved. */
    @Test
    fun renameElsewhere_afterFailedSave_keepsDraftAndNotSaved() = runTest {
        renameResult = None
        val sut = createSut()
        send(sut, ClassCommand.EditName("9c"))
        nineBDetails.value = details(schoolClass = nineB.copy(name = "9d"))
        runCurrent()
        assertEquals("9c", sut.uiState.value.name)
        assertEquals(NameSaveStatus.Failed, sut.uiState.value.saveStatus)
    }

    @Test
    fun reopen_whileSaving_usesSameWriter() = runTest {
        val gate = CompletableDeferred<Unit>().also { renameGates["9b A"] = it }
        val sut = createSut()
        send(sut, ClassCommand.EditName("9b A"))
        send(sut, ClassCommand.EditName("9b AB"))
        leaveAndReturnTo9b(sut)
        send(sut, ClassCommand.EditName("9b ABC"))

        gate.complete(Unit)
        runCurrent()
        assertEquals("9b" to "9b ABC", renames.last(), "all writes: $renames")
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)
    }

    @Test
    fun reopen_afterFailedRename_showsSaved() = runTest {
        renameResult = None
        val sut = createSut()
        send(sut, ClassCommand.EditName("9c"))
        assertEquals(NameSaveStatus.Failed, sut.uiState.value.saveStatus)

        leaveAndReturnTo9b(sut)
        assertEquals("9b", sut.uiState.value.name)
        assertEquals(NameSaveStatus.Saved, sut.uiState.value.saveStatus)
    }
}
