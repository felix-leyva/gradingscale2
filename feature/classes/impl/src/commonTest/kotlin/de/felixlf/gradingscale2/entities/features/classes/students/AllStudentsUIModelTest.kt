package de.felixlf.gradingscale2.entities.features.classes.students

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.jonas
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.lena
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.mia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.complete
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.details
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.summary
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentError
import de.felixlf.gradingscale2.entities.usecases.classes.RemovedClassMember
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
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
class AllStudentsUIModelTest {
    private val gradedMia = details(mia, summary("e1", complete(0.9)), summary("e2", complete(0.5)))
    private val detailsFlows = mutableMapOf<String, Flow<StudentDetails?>>(
        "mia" to MutableStateFlow(gradedMia),
        "lena" to MutableStateFlow(details(lena)),
    )
    private val subscriptions = mutableListOf<String>()
    private val renames = mutableListOf<Pair<String, String>>()
    private val renameGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private var renameResult: Option<Unit> = Some(Unit)
    private val removals = mutableListOf<Pair<String, String>>()
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private val deletes = mutableListOf<Pair<String, Int>>()
    private var deleteGate: CompletableDeferred<Unit>? = null
    private val deleteResults = ArrayDeque<Either<DeleteStudentError, DeletedStudent>>()
    private val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private val states = mutableListOf<AllStudentsUIState>()

    private val state get() = states.last()

    private fun TestScope.createSut(
        select: String? = null,
        collect: Boolean = true,
        scope: CoroutineScope = backgroundScope,
    ): AllStudentsUIModelImpl {
        val sut = AllStudentsUIModelImpl(
            scope = scope,
            getStudents = { MutableStateFlow(students()) },
            getClasses = { MutableStateFlow(summaries()) },
            getStudentDetails = { id -> (detailsFlows[id] ?: MutableStateFlow(null)).onStart { subscriptions += id } },
            renameStudent = { id, name ->
                renameGates[name]?.await()
                renames += id to name
                renameResult
            },
            studentActions = StudentActions(
                removeClassMember = { classId, studentId ->
                    removals += classId to studentId
                    RemovedClassMember(classId, mia).right()
                },
                restoreClassMember = { Some(Unit) },
                addClassMembers = { classId, ids, names ->
                    adds += Triple(classId, ids.toList(), names.toList())
                    Some(AddedClassMembers(classId, ids.toImmutableList(), persistentListOf()))
                },
                undoAddClassMembers = { Some(Unit) },
                deleteStudent = { id, confirmed ->
                    deleteGate?.await()
                    deletes += id to confirmed
                    deleteResults.removeFirstOrNull()
                        ?: DeletedStudent(mia, persistentListOf(), persistentListOf(), persistentListOf()).right()
                },
                restoreStudent = { Some(Unit) },
                showTextSnackbar = snackbars.recorder(),
                texts = FakeClassesTexts,
            ),
            getResultRounding = { roundings },
        )
        if (collect) backgroundScope.launch { sut.uiState.collect { states += it } }
        select?.let { sut.sendCommand(AllStudentsCommand.Select(it)) }
        runCurrent()
        return sut
    }

    private fun TestScope.send(sut: AllStudentsUIModelImpl, vararg commands: AllStudentsCommand) {
        commands.forEach { sut.sendCommand(it) }
        runCurrent()
    }

    @Test
    fun load_listsStudents_nothingOpen() = runTest {
        createSut()
        assertFalse(state.isLoading)
        assertEquals(listOf("jonas", "lena", "mia", "sofia"), state.rows.map { it.studentId })
        assertEquals(2, state.activeClassCount)
        assertNull(state.selectedStudentId)
        assertTrue(subscriptions.isEmpty())
    }

    @Test
    fun select_subscribesDetails_rowSelected() = runTest {
        createSut(select = "mia")
        assertEquals(listOf("mia"), subscriptions)
        assertEquals("mia", state.selectedStudentId)
        assertEquals("Mia Koch", state.selected?.name)
        assertEquals(listOf("mia"), state.rows.filter { it.isSelected }.map { it.studentId })
    }

    @Test
    fun chosenDecimals_changeTheOpenStudentAtOnce() = runTest {
        detailsFlows["mia"] = MutableStateFlow(details(mia, summary("a", complete(0.8766))))
        createSut(select = "mia")
        assertEquals("87.66", state.selected?.evaluations?.single()?.percentText)

        roundings.value = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole))
        runCurrent()

        assertEquals("88", state.selected?.evaluations?.single()?.percentText)
        assertEquals(listOf("mia"), subscriptions)
    }

    @Test
    fun select_sameIdTwice_oneSubscription() = runTest {
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Select("mia"))
        assertEquals(listOf("mia"), subscriptions)
    }

    @Test
    fun select_null_closes() = runTest {
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Select(null))
        assertNull(state.selectedStudentId)
        assertNull(state.selected)
    }

    @Test
    fun select_otherStudentPending_neverShowsPreviousDetails() = runTest {
        detailsFlows["jonas"] = MutableSharedFlow()
        val sut = createSut(select = "mia")
        val before = states.size
        send(sut, AllStudentsCommand.Select("jonas"))
        val after = states.drop(before)
        assertTrue(after.isNotEmpty())
        assertTrue(after.all { it.selectedStudentId == "jonas" && it.selected == null })
        (detailsFlows.getValue("jonas") as MutableSharedFlow<StudentDetails?>).emit(details(jonas))
        runCurrent()
        assertEquals("Jonas Weber", state.selected?.name)
    }

    @Test
    fun details_deletedElsewhere_closes() = runTest {
        createSut(select = "mia")
        (detailsFlows.getValue("mia") as MutableStateFlow<StudentDetails?>).value = null
        runCurrent()
        assertNull(state.selectedStudentId)
    }

    @Test
    fun details_goneThenRestored_staysClosed() = runTest {
        createSut(select = "mia")
        val miaFlow = detailsFlows.getValue("mia") as MutableStateFlow<StudentDetails?>
        miaFlow.value = null
        runCurrent()
        miaFlow.value = gradedMia
        runCurrent()
        assertNull(state.selectedStudentId)
        assertNull(state.selected)
        assertTrue(state.rows.none { it.isSelected })
    }

    @Test
    fun search_filters_echoIgnored() = runTest {
        val sut = createSut()
        send(sut, AllStudentsCommand.Search("mi"))
        assertEquals(listOf("mia"), state.rows.map { it.studentId })
        val count = states.size
        send(sut, AllStudentsCommand.Search("mi"))
        assertEquals(count, states.size)
    }

    @Test
    fun search_keptWhenSwitchingStudents() = runTest {
        val sut = createSut()
        send(sut, AllStudentsCommand.Search("mi"), AllStudentsCommand.Select("mia"), AllStudentsCommand.Select("lena"))
        assertEquals("mi", state.query)
    }

    @Test
    fun editName_writesInOrder_draftShown() = runTest {
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("M"))
        send(sut, AllStudentsCommand.EditName("Mi"))
        assertEquals(listOf("mia" to "M", "mia" to "Mi"), renames)
        // The stored details still say "Mia Koch": the draft wins.
        assertEquals("Mi", state.selected?.name)
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
    }

    @Test
    fun editName_echoOfStoredOrDraft_noWrite() = runTest {
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia Koch"))
        assertTrue(renames.isEmpty())
        send(sut, AllStudentsCommand.EditName("Mia K"), AllStudentsCommand.EditName("Mia K"))
        assertEquals(listOf("mia" to "Mia K"), renames)
    }

    @Test
    fun editName_failure_notSaved() = runTest {
        renameResult = None
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName(""))
        assertEquals(NameSaveStatus.Failed, state.selected?.saveStatus)
        assertTrue(state.selected!!.isNameMissing)
    }

    @Test
    fun editName_switchStudentWhileWriting_oldWriteFinishes_newStudentClean() = runTest {
        renameGates["Mia K"] = CompletableDeferred()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia K"), AllStudentsCommand.Select("lena"))
        assertEquals("Lena Hoffmann", state.selected?.name)
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
        renameGates.getValue("Mia K").complete(Unit)
        runCurrent()
        assertEquals(listOf("mia" to "Mia K"), renames)
        assertEquals("Lena Hoffmann", state.selected?.name)
    }

    @Test
    fun commands_withoutStudent_ignored() = runTest {
        val sut = createSut()
        send(sut, AllStudentsCommand.EditName("x"), AllStudentsCommand.RemoveFromClass("9b"), AllStudentsCommand.Delete)
        assertTrue(renames.isEmpty() && removals.isEmpty() && deletes.isEmpty())
    }

    @Test
    fun chips_removeAndAdd_namesFromStoredAndDraft() = runTest {
        val sut = createSut(select = "lena")
        send(sut, AllStudentsCommand.EditName("Lena H"), AllStudentsCommand.AddToClass("club"))
        assertEquals(listOf(Triple("club", listOf("lena"), emptyList<String>())), adds)
        assertEquals(listOf("studentAddedTo:Lena H:Spanish club"), snackbars.texts)

        send(sut, AllStudentsCommand.Select("mia"))
        send(sut, AllStudentsCommand.RemoveFromClass("9b"))
        assertEquals(listOf("9b" to "mia"), removals)
        assertEquals("studentRemovedFrom:Mia Koch:9b", snackbars.last().text)
    }

    @Test
    fun chips_unknownClass_noCall() = runTest {
        val sut = createSut(select = "lena")
        send(sut, AllStudentsCommand.RemoveFromClass("9b"), AllStudentsCommand.AddToClass("gone"))
        assertTrue(removals.isEmpty() && adds.isEmpty())
    }

    @Test
    fun delete_ungraded_closesWithUndoSnackbar() = runTest {
        val sut = createSut(select = "lena")
        send(sut, AllStudentsCommand.Delete)
        assertEquals(listOf("lena" to 0), deletes)
        assertNull(state.selectedStudentId)
        assertEquals(listOf("studentDeleted:Lena Hoffmann"), snackbars.texts)
        assertTrue(snackbars.single().onUndo != null)
    }

    @Test
    fun delete_graded_confirmationThenConfirmedCount() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        assertEquals(DeleteConfirmation("Mia Koch", persistentListOf("9b", "Spanish club"), 2), state.selected?.deleteConfirmation)
        assertFalse(state.selected!!.isDeleting)
        assertTrue(snackbars.isEmpty())

        send(sut, AllStudentsCommand.ConfirmDelete)
        assertEquals(listOf("mia" to 0, "mia" to 2), deletes)
        assertNull(state.selectedStudentId)
        assertEquals(listOf("studentDeleted:Mia Koch"), snackbars.texts)
    }

    @Test
    fun delete_gradedMeanwhile_asksAgainWithNewCount() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        deleteResults += DeleteStudentError.NeedsConfirmation(3).left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        send(sut, AllStudentsCommand.ConfirmDelete)
        assertEquals(3, state.selected?.deleteConfirmation?.gradedEvaluationCount)
        send(sut, AllStudentsCommand.ConfirmDelete)
        assertEquals(listOf("mia" to 0, "mia" to 2, "mia" to 3), deletes)
        assertNull(state.selectedStudentId)
    }

    @Test
    fun delete_cancel_clearsWithoutCall() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        send(sut, AllStudentsCommand.CancelDelete)
        assertNull(state.selected?.deleteConfirmation)
        assertEquals("mia", state.selectedStudentId)
        send(sut, AllStudentsCommand.ConfirmDelete)
        assertEquals(listOf("mia" to 0), deletes)
    }

    @Test
    fun delete_notFound_closesSilently() = runTest {
        deleteResults += DeleteStudentError.NotFound.left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        assertNull(state.selectedStudentId)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun delete_writeFailed_confirmationClosed_studentStaysOpen() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        deleteResults += DeleteStudentError.WriteFailed.left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        send(sut, AllStudentsCommand.ConfirmDelete)
        assertEquals("mia", state.selectedStudentId)
        assertNull(state.selected?.deleteConfirmation)
        assertFalse(state.selected!!.isDeleting)
        assertEquals(listOf("deleteStudentFailed"), snackbars.texts)
    }

    @Test
    fun delete_doubleTap_oneCall() = runTest {
        deleteGate = CompletableDeferred()
        val sut = createSut(select = "lena")
        send(sut, AllStudentsCommand.Delete, AllStudentsCommand.Delete)
        assertTrue(state.selected!!.isDeleting)
        deleteGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf("lena" to 0), deletes)
    }

    @Test
    fun confirm_doubleTap_oneCall() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        deleteGate = CompletableDeferred()
        send(sut, AllStudentsCommand.ConfirmDelete, AllStudentsCommand.ConfirmDelete)
        assertTrue(state.selected!!.isDeleting)
        deleteGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf("mia" to 0, "mia" to 2), deletes)
    }

    @Test
    fun delete_switchStudentWhileInFlight_resultLeavesNewStudentAlone() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        deleteGate = CompletableDeferred()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete, AllStudentsCommand.Select("lena"))
        // Lena is not blocked by Mia's running delete.
        assertFalse(state.selected!!.isDeleting)
        deleteGate!!.complete(Unit)
        runCurrent()
        assertEquals("lena", state.selectedStudentId)
        assertNull(state.selected?.deleteConfirmation)
        assertFalse(state.selected!!.isDeleting)
    }

    @Test
    fun delete_failureAfterClose_snackbarShown_stateUntouched() = runTest {
        deleteResults += DeleteStudentError.NeedsConfirmation(2).left()
        deleteResults += DeleteStudentError.WriteFailed.left()
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.Delete)
        deleteGate = CompletableDeferred()
        send(sut, AllStudentsCommand.ConfirmDelete, AllStudentsCommand.Select(null))
        deleteGate!!.complete(Unit)
        runCurrent()
        assertNull(state.selectedStudentId)
        assertEquals(listOf("deleteStudentFailed"), snackbars.texts)
    }

    @Test
    fun delete_deletedAfterReopeningSameStudent_closes() = runTest {
        deleteGate = CompletableDeferred()
        val sut = createSut(select = "lena")
        send(sut, AllStudentsCommand.Delete, AllStudentsCommand.Select(null), AllStudentsCommand.Select("lena"))
        deleteGate!!.complete(Unit)
        runCurrent()
        assertNull(state.selectedStudentId)
    }

    /** Like the database: every (re)collection answers a little later, never synchronously. */
    private fun answersLater(details: StudentDetails) = flow {
        delay(10)
        emit(details)
        awaitCancellation()
    }

    /** Back from another app after more than the 5 s stop timeouts: the sheet must not close and open again. */
    @Test
    fun resubscribe_keepsOpenStudent() = runTest {
        detailsFlows["mia"] = answersLater(gradedMia)
        val sut = createSut(select = "mia", collect = false)
        val firstVisit = backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(100)
        assertEquals("Mia Koch", state.selected?.name)
        firstVisit.cancel()
        advanceTimeBy(11_000)
        states.clear()

        backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(100)
        assertEquals(listOf("mia", "mia"), subscriptions)
        assertEquals(listOf<String?>("Mia Koch"), states.map { it.selected?.name })
    }

    @Test
    fun resubscribe_thenOtherStudent_loadsWithoutThePreviousOne() = runTest {
        detailsFlows["mia"] = answersLater(gradedMia)
        detailsFlows["lena"] = answersLater(details(lena))
        val sut = createSut(select = "mia", collect = false)
        val firstVisit = backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(100)
        firstVisit.cancel()
        advanceTimeBy(11_000)
        backgroundScope.launch { sut.uiState.collect { states += it } }
        advanceTimeBy(100)
        states.clear()

        sut.sendCommand(AllStudentsCommand.Select("lena"))
        advanceTimeBy(100)
        assertEquals(listOf(null, "Lena Hoffmann"), states.map { it.selected?.name })
    }

    @Test
    fun renameElsewhere_isShown() = runTest {
        val miaFlow = detailsFlows.getValue("mia") as MutableStateFlow<StudentDetails?>
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia K"))
        miaFlow.value = details(mia.copy(name = "Mia K"))
        runCurrent()
        assertEquals("Mia K", state.selected?.name)

        miaFlow.value = details(mia.copy(name = "Mia Krause"))
        runCurrent()
        assertEquals("Mia Krause", state.selected?.name)
    }

    /** Main-immediate handles every state change at once, in the middle of a command (same test as for the class name). */
    @Test
    fun editName_backToTheStoredName_lateAnswerOfTheEarlierWrite_draftWins() = runTest {
        val miaFlow = detailsFlows.getValue("mia") as MutableStateFlow<StudentDetails?>
        val sut = createSut(select = "mia", scope = backgroundScope + UnconfinedTestDispatcher(testScheduler))
        send(sut, AllStudentsCommand.EditName("Mia Kochx"))
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
        val gate = CompletableDeferred<Unit>().also { renameGates["Mia Koch"] = it }
        send(sut, AllStudentsCommand.EditName("Mia Koch"))
        miaFlow.value = details(mia.copy(name = "Mia Kochx"))
        runCurrent()
        assertEquals("Mia Koch", state.selected?.name)

        gate.complete(Unit)
        miaFlow.value = gradedMia
        runCurrent()
        assertEquals("Mia Koch", state.selected?.name)
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
    }

    /** A letter typed and deleted again: both writes end before the database reports the first one. */
    @Test
    fun editName_typeAndDelete_lateReportOfTheFirstWrite_draftWins() = runTest {
        val miaFlow = detailsFlows.getValue("mia") as MutableStateFlow<StudentDetails?>
        val gate = CompletableDeferred<Unit>().also { renameGates["Mia Kochx"] = it }
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia Kochx"))
        send(sut, AllStudentsCommand.EditName("Mia Koch"))
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("mia" to "Mia Kochx", "mia" to "Mia Koch"), renames)

        miaFlow.value = details(mia.copy(name = "Mia Kochx"))
        runCurrent()
        assertEquals("Mia Koch", state.selected?.name, "the deleted letter came back")

        miaFlow.value = details(mia.copy(name = "Mia Krause"))
        runCurrent()
        assertEquals("Mia Krause", state.selected?.name)
    }

    @Test
    fun reopen_whileSaving_usesSameWriter() = runTest {
        val gate = CompletableDeferred<Unit>().also { renameGates["Mia A"] = it }
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia A"))
        send(sut, AllStudentsCommand.EditName("Mia AB"))
        send(sut, AllStudentsCommand.Select("lena"))
        send(sut, AllStudentsCommand.Select("mia"))
        send(sut, AllStudentsCommand.EditName("Mia ABC"))

        gate.complete(Unit)
        runCurrent()
        assertEquals("mia" to "Mia ABC", renames.last(), "all writes: $renames")
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
    }

    @Test
    fun reopen_afterFailedRename_showsSaved() = runTest {
        renameResult = None
        val sut = createSut(select = "mia")
        send(sut, AllStudentsCommand.EditName("Mia K"))
        assertEquals(NameSaveStatus.Failed, state.selected?.saveStatus)

        send(sut, AllStudentsCommand.Select("lena"))
        send(sut, AllStudentsCommand.Select("mia"))
        assertEquals("Mia Koch", state.selected?.name)
        assertEquals(NameSaveStatus.Saved, state.selected?.saveStatus)
    }
}
