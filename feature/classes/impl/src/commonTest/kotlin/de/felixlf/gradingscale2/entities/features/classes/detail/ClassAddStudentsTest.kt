package de.felixlf.gradingscale2.entities.features.classes.detail

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.Close
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.Confirm
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.EditPaste
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.Filter
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.Open
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.Search
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.SelectTab
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.ToggleDifferentPerson
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.TogglePick
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand.ToggleSelectAll
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsStateBuilder
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.BOARD_PASTE
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.add8b
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addClub
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldStudents
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldSummaries
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.details
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineA
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withMembers
import de.felixlf.gradingscale2.entities.features.classes.common.FakeClassesTexts
import de.felixlf.gradingscale2.entities.features.classes.common.RecordedSnackbar
import de.felixlf.gradingscale2.entities.features.classes.common.recorder
import de.felixlf.gradingscale2.entities.features.classes.common.texts
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.AddedClassMembers
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ClassAddStudentsTest {
    private val adds = mutableListOf<Triple<String, List<String>, List<String>>>()
    private val undone = mutableListOf<AddedClassMembers>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private var addResult: Option<AddedClassMembers> = Some(added(3))
    private var undoResult: Option<Unit> = Some(Unit)
    private var addGate: CompletableDeferred<Unit>? = null
    private val local = MutableStateFlow(ClassLocalState(classId = "9b"))

    private fun added(count: Int) = AddedClassMembers(
        "9b",
        (1..count).map {
            "id$it"
        }.let { persistentListOf(*it.toTypedArray()) },
        persistentListOf(),
    )

    private fun found(
        schoolClass: SchoolClass = nineB,
        classes: List<SchoolClass> = listOf(
            add8b,
            nineA,
            schoolClass,
            addClub,
        ),
    ) = ClassStored.Found(
        classId = schoolClass.id,
        details = details(schoolClass = schoolClass, evaluations = emptyList(), classes = classes),
        students = addWorldStudents(classes = classes),
        classes = addWorldSummaries(classes),
    )

    private val draft: AddStudentsDraft get() = local.value.addStudents

    private fun TestScope.createSut() = ClassAddStudents(
        scope = backgroundScope,
        local = local,
        memberActions = ClassMemberActions(
            addClassMembers = { classId, ids, names ->
                addGate?.await()
                adds += Triple(classId, ids.toList(), names.toList())
                addResult
            },
            undoAddClassMembers = {
                undone += it
                undoResult
            },
            removeClassMember = { _, _ -> RemoveClassMemberError.NotMember.left() },
            restoreClassMember = { Some(Unit) },
            showTextSnackbar = snackbars.recorder(),
            texts = FakeClassesTexts,
        ),
    )

    private fun TestScope.send(sut: ClassAddStudents, vararg commands: AddStudentsCommand, found: ClassStored.Found = found()) {
        commands.forEach { sut.handle(found, className = "9b", command = it) }
        runCurrent()
    }

    private fun state(found: ClassStored.Found = found()) =
        AddStudentsStateBuilder.of(found.details.schoolClass, found.students, found.classes, "9b", draft)

    @Test
    fun open_close_reopenKeepsTheDraft() = runTest {
        val sut = createSut()
        send(sut, Close)
        assertFalse(draft.isOpen)

        send(sut, Open, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"), SelectTab(AddStudentsTab.OtherClasses))
        send(sut, Filter("club"), Search("so"), TogglePick("sofia"), Close)
        assertFalse(draft.isOpen)
        assertNull(state())

        send(sut, Open)
        assertEquals(
            AddStudentsDraft(
                isOpen = true,
                tab = AddStudentsTab.OtherClasses,
                pasteText = BOARD_PASTE,
                differentPersonRows = persistentMapOf(2 to "Sofia Wolf"),
                query = "so",
                filterClassId = "club",
                pickedIds = persistentSetOf("sofia"),
            ),
            draft,
        )
    }

    @Test
    fun commands_whileClosed_ignored() = runTest {
        val sut = createSut()
        send(sut, EditPaste("Nina"), TogglePick("sofia"), Confirm)
        assertEquals(AddStudentsDraft(), draft)
        assertTrue(adds.isEmpty())
    }

    @Test
    fun toggle_existingThenBack() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"))
        assertEquals(persistentMapOf(2 to "Sofia Wolf"), draft.differentPersonRows)
        assertEquals(3, state()?.paste?.newCount)

        send(sut, ToggleDifferentPerson(2, "Sofia Wolf"))
        assertTrue(draft.differentPersonRows.isEmpty())
    }

    @Test
    fun toggle_skippedPlainNewOutOfRangeOrStale_noChange() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE))
        val before = draft
        send(
            sut,
            ToggleDifferentPerson(3, "Jonas Weber"),
            ToggleDifferentPerson(0, "Nina Hartmann"),
            ToggleDifferentPerson(99, "Sofia Wolf"),
        )
        assertSame(before, draft)

        send(sut, EditPaste("Nina Hartmann\nOle Peters\nJonas Weber"), ToggleDifferentPerson(2, "Sofia Wolf"))
        assertTrue(draft.differentPersonRows.isEmpty(), "a tap that raced with an edit flips nothing")
    }

    @Test
    fun editPaste_keepsOnlyOverridesWhoseLineIsUnchanged() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"))

        send(sut, EditPaste("Nina Hartman\nOle Peters\nSofia Wolf\nJonas Weber"))
        assertEquals(persistentMapOf(2 to "Sofia Wolf"), draft.differentPersonRows, "other line edited")

        send(sut, EditPaste("Nina Hartman\nOle Peters\n   Sofia Wolf  \nJonas Weber"))
        assertEquals(persistentMapOf(2 to "Sofia Wolf"), draft.differentPersonRows, "whitespace only")

        send(sut, EditPaste("Nina Hartman\nOle Peters\nsofia wolf\nJonas Weber"))
        assertTrue(draft.differentPersonRows.isEmpty(), "case only")

        send(
            sut,
            EditPaste(BOARD_PASTE),
            ToggleDifferentPerson(2, "Sofia Wolf"),
            EditPaste("Nina Hartmann\nOle Peters\nMia Koch\nJonas Weber"),
        )
        assertTrue(draft.differentPersonRows.isEmpty(), "other name")

        send(sut, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"), EditPaste("Anna\n$BOARD_PASTE"))
        assertTrue(draft.differentPersonRows.isEmpty(), "line inserted above")
    }

    @Test
    fun editPaste_sameText_noStateChange() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"))
        val before = local.value
        send(sut, EditPaste(BOARD_PASTE))
        assertSame(before, local.value)
    }

    @Test
    fun picks_toggle_ignoresMembersAndUnknownIds_surviveFilterSearchAndTab() = runTest {
        val sut = createSut()
        send(sut, Open, TogglePick("sofia"), TogglePick("tim"), TogglePick("tim"), TogglePick("jonas"), TogglePick("ghost"))
        assertEquals(persistentSetOf("sofia"), draft.pickedIds)

        send(sut, Filter("8b"), Search("emre"), SelectTab(AddStudentsTab.OtherClasses), SelectTab(AddStudentsTab.TypeOrPaste))
        assertEquals(persistentSetOf("sofia"), draft.pickedIds)
        assertEquals(1, state()?.otherClasses?.selectedCount)
    }

    @Test
    fun picks_studentWhoJoinedTheClass_neitherCountedNorSent() = runTest {
        val sut = createSut()
        send(sut, Open, SelectTab(AddStudentsTab.OtherClasses), TogglePick("sofia"), TogglePick("tim"))
        val timJoined = found(nineB.withMembers("jonas", "mia", "tim"))
        assertEquals(1, state(timJoined)?.otherClasses?.selectedCount)

        send(sut, Confirm, found = timJoined)
        assertEquals(listOf(Triple("9b", listOf("sofia"), emptyList<String>())), adds)
    }

    @Test
    fun picks_addCountFollowsTheVisibleTab() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), TogglePick("sofia"), TogglePick("tim"))
        assertEquals(3, state()?.addCount)
        send(sut, SelectTab(AddStudentsTab.OtherClasses))
        assertEquals(2, state()?.addCount)
    }

    @Test
    fun selectAll_picksVisibleCandidates_thenUnpicksThem_otherPicksKept() = runTest {
        val sut = createSut()
        send(sut, Open, TogglePick("david"), Filter("club"), ToggleSelectAll)
        assertEquals(persistentSetOf("david", "clara", "sofia", "tim"), draft.pickedIds)
        assertEquals(true, state()?.otherClasses?.selectAll?.isChecked)

        send(sut, ToggleSelectAll)
        assertEquals(persistentSetOf("david"), draft.pickedIds)
    }

    @Test
    fun selectAll_withSearch_onlyVisible_andNeverForAllClasses() = runTest {
        val sut = createSut()
        send(sut, Open, ToggleSelectAll)
        assertTrue(draft.pickedIds.isEmpty(), "All classes offers no select all")

        send(sut, Filter("club"), Search("a"), ToggleSelectAll)
        assertEquals(persistentSetOf("clara", "sofia"), draft.pickedIds)
    }

    @Test
    fun confirm_paste_sendsExistingIdsAndNewNames_resetsAndCloses_snackbarWithUndo() = runTest {
        val sut = createSut()
        send(sut, Open, Filter("club"), TogglePick("tim"), Search("t"), EditPaste(BOARD_PASTE), Confirm)

        assertEquals(listOf(Triple("9b", listOf("sofia"), listOf("Nina Hartmann", "Ole Peters"))), adds)
        assertEquals(AddStudentsDraft(filterClassId = "club"), draft, "closed, both tabs' input cleared, tab and filter kept")
        assertEquals(listOf("studentsAdded:3:9b"), snackbars.texts)

        snackbars.single().onUndo?.invoke()
        assertEquals(listOf(added(3)), undone)
    }

    @Test
    fun confirm_paste_withOverride_sofiaIsANewStudent() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), ToggleDifferentPerson(2, "Sofia Wolf"), Confirm)
        assertEquals(listOf(Triple("9b", emptyList<String>(), listOf("Nina Hartmann", "Ole Peters", "Sofia Wolf"))), adds)
    }

    @Test
    fun confirm_snackbarCount_isWhatWasReallyAdded_undoFailure() = runTest {
        addResult = Some(added(2))
        undoResult = None
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        assertEquals(listOf("studentsAdded:2:9b"), snackbars.texts)

        snackbars.single().onUndo?.invoke()
        assertEquals(listOf("studentsAdded:2:9b", "undoFailed"), snackbars.texts)
    }

    @Test
    fun confirm_otherClasses_idsInStoredOrder_noNewNames_keepsOtherTab() = runTest {
        val sut = createSut()
        send(sut, Open, SelectTab(AddStudentsTab.OtherClasses), TogglePick("tim"), TogglePick("sofia"), Confirm)
        assertEquals(listOf(Triple("9b", listOf("sofia", "tim"), emptyList<String>())), adds)
        assertEquals(AddStudentsDraft(tab = AddStudentsTab.OtherClasses), draft)
    }

    @Test
    fun confirm_someEmpty_closesWithoutSnackbar() = runTest {
        addResult = Some(AddedClassMembers("9b", persistentListOf(), persistentListOf()))
        val sut = createSut()
        send(sut, Open, SelectTab(AddStudentsTab.OtherClasses), TogglePick("tim"), Confirm)
        assertFalse(draft.isOpen)
        assertTrue(snackbars.isEmpty())
    }

    @Test
    fun confirm_nothingToAdd_noCall() = runTest {
        val sut = createSut()
        send(sut, Open, EditPaste("Jonas Weber"), Confirm, SelectTab(AddStudentsTab.OtherClasses), Confirm)
        assertTrue(adds.isEmpty())
        assertTrue(draft.isOpen)
    }

    @Test
    fun confirm_doubleTapWhileWriting_oneCall() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm, Confirm)
        assertTrue(draft.isAdding)
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(1, adds.size)
    }

    @Test
    fun confirm_none_windowOpen_inlineErrorInputKept_noSnackbar_nextConfirmClearsIt() = runTest {
        addResult = None
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        assertEquals(AddStudentsDraft(isOpen = true, pasteText = BOARD_PASTE, hasFailed = true), draft)
        assertTrue(snackbars.isEmpty())
        assertEquals(true, state()?.hasFailed)

        addGate = CompletableDeferred()
        send(sut, Confirm)
        assertFalse(draft.hasFailed)
        assertTrue(draft.isAdding)
    }

    @Test
    fun confirm_inputFrozenWhileAdding_closeStillWorks() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        val adding = draft
        send(
            sut,
            EditPaste("Other"),
            ToggleDifferentPerson(2, "Sofia Wolf"),
            Search("so"),
            Filter("club"),
            TogglePick("tim"),
            ToggleSelectAll,
            SelectTab(AddStudentsTab.OtherClasses),
        )
        assertSame(adding, draft)

        send(sut, Close)
        assertFalse(draft.isOpen)
        assertTrue(draft.isAdding)
    }

    @Test
    fun confirm_none_thenInputAcceptedAgain() = runTest {
        addResult = None
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        send(sut, EditPaste("Nina Hartmann"))
        assertEquals("Nina Hartmann", draft.pasteText)
    }

    @Test
    fun confirm_closedDuringSuccessfulAdd_completes_snackbar_reset() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm, Close)
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(AddStudentsDraft(), draft)
        assertEquals(listOf("studentsAdded:3:9b"), snackbars.texts)
    }

    @Test
    fun confirm_closedDuringFailedAdd_saveFailedSnackbar_nextOpenShowsNoErrorAndKeepsInput() = runTest {
        addResult = None
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm, Close)
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(listOf("saveFailed"), snackbars.texts)
        assertTrue(draft.hasFailed)

        send(sut, Open)
        assertEquals(AddStudentsDraft(isOpen = true, pasteText = BOARD_PASTE), draft)
    }

    @Test
    fun confirm_classSwitchedDuringAdd_otherClassUntouched_failureBecomesSnackbar() = runTest {
        addResult = None
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        local.value = ClassLocalState(classId = "9a", visit = 1)
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(ClassLocalState(classId = "9a", visit = 1), local.value)
        assertEquals(listOf("saveFailed"), snackbars.texts)
    }

    @Test
    fun confirm_classSwitchedDuringSuccessfulAdd_otherClassUntouched() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste(BOARD_PASTE), Confirm)
        local.value = ClassLocalState(classId = "9a", visit = 1)
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(ClassLocalState(classId = "9a", visit = 1), local.value)
        assertEquals(listOf("studentsAdded:3:9b"), snackbars.texts)
    }

    /** 9b → 9a → 9b while the add runs: 9b is open again, but it is a new visit with its own draft. */
    private fun TestScope.leaveAndReturnTo9b() {
        local.value = ClassLocalState(classId = "9a", visit = 1)
        runCurrent()
        local.value = ClassLocalState(classId = "9b", visit = 2)
        runCurrent()
    }

    @Test
    fun loadABA_duringAdd_keepsNewDraft() = runTest {
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste("Nina Hartmann"), Confirm)
        leaveAndReturnTo9b()
        send(sut, Open, EditPaste("Ole Peters"))
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(AddStudentsDraft(isOpen = true, pasteText = "Ole Peters"), draft)
        assertEquals(listOf("studentsAdded:3:9b"), snackbars.texts)
    }

    @Test
    fun loadABA_duringFailedAdd_snackbarInsteadOfErrorInTheNewWindow() = runTest {
        addResult = None
        addGate = CompletableDeferred()
        val sut = createSut()
        send(sut, Open, EditPaste("Nina Hartmann"), Confirm)
        leaveAndReturnTo9b()
        send(sut, Open, EditPaste("Ole Peters"))
        addGate?.complete(Unit)
        runCurrent()
        assertEquals(AddStudentsDraft(isOpen = true, pasteText = "Ole Peters"), draft)
        assertEquals(listOf("saveFailed"), snackbars.texts)
    }

    @Test
    fun commands_decideFromTheGivenStoredData() = runTest {
        val sut = createSut()
        send(sut, Open, Filter("club"))
        val timJoined = found(nineB.withMembers("jonas", "mia", "tim"))
        send(sut, ToggleSelectAll, found = timJoined)
        assertEquals(persistentSetOf("clara", "sofia"), draft.pickedIds)
    }
}
