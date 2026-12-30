package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.None
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.RUBRIC_ID
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Another device changes the rubric of the open editor (#122). */
@OptIn(ExperimentalCoroutinesApi::class)
class OtherDeviceChangesTest {
    private val opened = storedRubric()

    /** One device: what it has stored, its sync and its open editor. */
    private inner class Device(
        scope: TestScope,
        rubric: Rubric = opened,
        val sync: FakeEditorSync = FakeEditorSync(),
        val storedScales: MutableStateFlow<ImmutableList<GradeScale>> = MutableStateFlow(scales),
    ) {
        val storage = FakeRubricStorage(rubric)
        val events = mutableListOf<EditRubricUIEvent>()
        val editor = EditRubricUIModelImpl(
            scope = scope.backgroundScope,
            getRubric = { storage.stored },
            getAllGradeScales = { storedScales },
            getRubricUsage = { flowOf(notInUse) },
            getCriteriaGradeCount = { flowOf(CriterionGradeCount(gradeCount = 0, studentCount = 0, evaluationCount = 0)) },
            saveEditedRubric = { base, edited, _ -> storage.save(base, edited) },
            duplicateRubric = { _, _ -> None },
            canRestoreDeletedScale = { flowOf(false) },
            restoreDeletedScale = { _, _ -> error("not used") },
            combineWithStoredRubric = storage::combine,
            editorSync = sync,
            getSyncWord = { flowOf(SyncWord.Unsaid) },
            showSnackbar = { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed },
        )
        val notes: List<OtherDeviceNote> get() = events.filterIsInstance<EditRubricUIEvent.OtherDeviceChanged>().map { it.note }
        val state get() = editor.uiState.value

        init {
            scope.backgroundScope.launch { editor.uiState.collect {} }
            scope.backgroundScope.launch { editor.eventFlow().collect { events += it } }
        }

        fun type(name: String) = editor.sendCommand(EditRubricCommand.SetName(name))

        /** A pull stores the change and then reports it. */
        fun pull(deviceId: String = "windows", change: (Rubric) -> Rubric) {
            storage.stored.value = change(storage.stored.value)
            sync.report(deviceId)
        }
    }

    private fun TestScope.openEditor(
        rubric: Rubric = opened,
        sync: FakeEditorSync = FakeEditorSync(),
    ) = Device(this, rubric, sync).also {
        it.editor.sendCommand(EditRubricCommand.Load(RUBRIC_ID))
        runCurrent()
    }

    private fun TestScope.pauseInTyping() {
        advanceTimeBy(EditRubricUIModelImpl.SAVE_DEBOUNCE_MILLIS + 1)
        runCurrent()
    }

    /** Slower than the auto-save, so that nothing is unsaved after each letter. */
    private fun TestScope.saveEachOf(vararg names: String, type: (String) -> Unit) = names.forEach { name ->
        advanceTimeBy(1_000)
        type(name)
        pauseInTyping()
    }

    private fun updated(vararg parts: RubricPart, device: String? = "Windows") =
        OtherDeviceNote(device, persistentSetOf(*parts), isCombined = false, noticeIds = persistentSetOf())

    @Test
    fun withoutOwnChanges_theChangeIsShownAndNamed_andNothingIsSaved() = runTest {
        val device = openEditor()

        device.pull { it.copy(criteria = withoutGrammar) }
        pauseInTyping()

        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals("Oral exam", device.state.name)
        assertEquals(listOf(updated(RubricPart.Criteria)), device.notes)
        assertEquals(emptyList(), device.storage.saves)
        assertEquals(SaveStatus.Saved, device.state.saveStatus)
    }

    /** A change that nobody reports stays out of the editor, as before (#114). */
    @Test
    fun aStoredChangeWithoutAReport_orWithOneForAnotherRubric_isNotShown() = runTest {
        val device = openEditor()

        device.storage.stored.value = opened.copy(name = "There")
        device.sync.report(rubricId = "other")
        pauseInTyping()

        assertEquals("Oral exam", device.state.name)
        assertEquals(emptyList(), device.notes)
    }

    /** The copy that waits for the pause in typing is from before the change: written as it is, it would undo it. */
    @Test
    fun duringThePauseInTyping_bothChangesAreKept_onScreenAndInStorage() = runTest {
        val device = openEditor()
        device.type("Typed")
        advanceTimeBy(200)

        device.pull { it.copy(criteria = withoutGrammar) }
        runCurrent()

        assertEquals("Typed", device.state.name)
        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals(emptyList(), device.storage.saves)
        assertEquals(SaveStatus.Pending, device.state.saveStatus)

        advanceTimeBy(301)
        runCurrent()

        val saved = device.storage.saves.single()
        assertEquals("Typed" to withoutGrammar, saved.name to saved.criteria)
        assertEquals(listOf(updated(RubricPart.Criteria).copy(isCombined = true)), device.notes)
    }

    @Test
    fun duringARunningWrite_theChangeIsTakenInAfterwards_andNeverUndone() = runTest {
        val device = openEditor()
        val write = CompletableDeferred<Unit>()
        device.storage.saveGates += write
        // The write read storage after the pull, so it keeps the change. The report comes while it still runs.
        device.storage.stored.value = opened.copy(criteria = withoutGrammar)
        device.type("First")
        pauseInTyping()
        device.type("Second")
        device.sync.report()
        runCurrent()
        assertEquals(0, device.storage.looks)

        write.complete(Unit)
        runCurrent()
        assertEquals("Second" to withoutGrammar, device.state.let { it.name to it.criteria })
        assertEquals(listOf("First"), device.storage.saves.map { it.name })
        pauseInTyping()

        assertEquals(listOf("First", "Second"), device.storage.saves.map { it.name })
        assertEquals(listOf(withoutGrammar), device.storage.saves.map { it.criteria }.distinct())
        assertEquals(listOf(updated(RubricPart.Criteria).copy(isCombined = true)), device.notes)
    }

    /** The pull was in time for the write to keep its change, which the editor has not seen yet. */
    @Test
    fun aChangeThatTheEditorsOwnWriteKept_isShownToo() = runTest {
        val device = openEditor()
        device.type("Typed")
        device.storage.stored.value = opened.copy(criteria = withoutGrammar)
        pauseInTyping()
        assertEquals(withoutGrammar, device.storage.stored.value.criteria)
        assertEquals(opened.criteria, device.state.criteria)

        device.sync.report()
        runCurrent()

        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals("Typed", device.state.name)
        assertEquals(listOf(updated(RubricPart.Criteria)), device.notes)
    }

    @Test
    fun whatIsTypedDuringTheLook_isMergedToo() = runTest {
        val device = openEditor()
        val look = CompletableDeferred<Unit>()
        device.storage.lookGates += look
        device.pull { it.copy(criteria = withoutGrammar) }
        runCurrent()

        device.type("Typed")
        look.complete(Unit)
        pauseInTyping()

        assertEquals("Typed", device.state.name)
        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals("Typed" to withoutGrammar, device.storage.stored.value.let { it.name to it.criteria })
        assertTrue(device.notes.single().isCombined)
    }

    @Test
    fun aPartChangedOnBothDevices_staysAsTyped_andIsNotNamed() = runTest {
        val device = openEditor()
        device.type("Mine")

        device.pull { it.copy(name = "Theirs", subject = "French") }
        pauseInTyping()

        assertEquals("Mine", device.state.name)
        assertEquals("Mine" to "French", device.storage.stored.value.let { it.name to it.subject })
        assertEquals(listOf(updated(RubricPart.Subject).copy(isCombined = true)), device.notes)
    }

    /** #372: each pause in typing saves, and what was saved has soon been sent. For storage it is no change of this device then. */
    @Test
    fun whileTyping_theNameStays_alsoWhenEachLetterWasAlreadySaved() = runTest {
        val device = openEditor()
        saveEachOf("M", "Mi", "Min", type = device::type)
        assertEquals("Min", device.storage.stored.value.name)

        device.pull { it.copy(name = "Theirs", subject = "French") }
        runCurrent()
        assertEquals("Min", device.state.name)
        pauseInTyping()

        assertEquals("Min" to "French", device.storage.stored.value.let { it.name to it.subject })
        assertEquals(listOf(updated(RubricPart.Subject).copy(isCombined = true)), device.notes)
        device.type("Mine")
        pauseInTyping()
        assertEquals("Mine", device.storage.stored.value.name)
    }

    @Test
    fun whileTyping_criteriaNamesWeightsAndTexts_stayToo() = runTest {
        val device = openEditor()
        val (mine, theirs) = opened.descriptors.take(2)
        val typedTree = opened.criteria.map { it.copy(name = it.name + "!") }.toPersistentList()
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(typedTree))
        device.editor.sendCommand(EditRubricCommand.EditDescriptor(DescriptorEdit(mine.criterionId, mine.levelKey, "Mine")))
        pauseInTyping()

        device.pull { rubric ->
            rubric.copy(
                criteria = opened.criteria.map { it.copy(weight = 1.0 / opened.criteria.size) }.toPersistentList(),
                descriptors = opened.descriptors.map { it.copy(text = "Theirs") }.toPersistentList(),
            )
        }
        pauseInTyping()

        listOf(device.state.criteria to device.state.descriptors, device.storage.stored.value.let { it.criteria to it.descriptors })
            .forEach { (criteria, descriptors) ->
                val texts = descriptors.associate { (it.criterionId to it.levelKey) to it.text }
                assertEquals(typedTree, criteria)
                assertEquals("Mine", texts[mine.criterionId to mine.levelKey])
                assertEquals("Theirs", texts[theirs.criterionId to theirs.levelKey])
            }
    }

    /** What was left alone is not being typed any more: the later change of the other device is taken. */
    @Test
    fun fiveSecondsAfterTheLastLetter_theChangeIsTaken() = runTest {
        listOf(4_998L to "Mine", 5_000L to "Theirs").forEach { (pause, expected) ->
            val device = openEditor()
            device.type("Mine")
            advanceTimeBy(pause)
            runCurrent()

            device.pull { it.copy(name = "Theirs") }
            pauseInTyping()

            assertEquals(expected to expected, device.state.name to device.storage.stored.value.name, "after $pause ms")
        }
    }

    @Test
    fun typingInOnePart_doesNotHoldAnotherOneFromBefore() = runTest {
        val device = openEditor()
        device.type("Mine")
        advanceTimeBy(4_000)
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        advanceTimeBy(2_000)

        device.pull { it.copy(name = "Theirs", criteria = opened.criteria) }
        pauseInTyping()

        assertEquals("Theirs" to withoutGrammar, device.state.let { it.name to it.criteria })
        assertEquals("Theirs" to withoutGrammar, device.storage.stored.value.let { it.name to it.criteria })
    }

    @Test
    fun aLetterThatWasDeletedAgain_isTypingToo() = runTest {
        val device = openEditor()
        saveEachOf("Oral examm", "Oral exam", type = device::type)

        device.pull { it.copy(name = "Theirs") }
        pauseInTyping()

        assertEquals("Oral exam" to "Oral exam", device.state.name to device.storage.stored.value.name)
    }

    @Test
    fun theNameFromBeforeTheTyping_doesNotComeBack() = runTest {
        val device = openEditor()
        saveEachOf("Mine", type = device::type)

        device.pull { it.copy(name = "Oral exam") }
        pauseInTyping()

        assertEquals("Mine" to "Mine", device.state.name to device.storage.stored.value.name)
    }

    /** The name came from the other device a moment ago, so nobody has typed it here. */
    @Test
    fun whatWasTakenDuringTheTyping_isReplacedByTheNextChange() = runTest {
        val device = openEditor()
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        pauseInTyping()
        device.pull { it.copy(name = "Theirs") }
        runCurrent()

        device.pull { it.copy(name = "Theirs 2") }
        pauseInTyping()

        assertEquals("Theirs 2" to withoutGrammar, device.state.let { it.name to it.criteria })
        assertEquals(1, device.storage.saves.size)
    }

    /** One tap is no typing. What the levels were before it must not count as typed either, although a name is being typed. */
    @Test
    fun aChosenScale_doesNotHoldAgainstALaterOne() = runTest {
        val device = openEditor()
        device.type("Mine")
        device.editor.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        pauseInTyping()

        device.pull { it.copy(name = "Theirs", gradeScaleId = kmk.id) }
        pauseInTyping()

        assertEquals("Mine" to kmk, device.state.let { it.name to it.gradeScale })
        assertEquals("Mine" to kmk.id, device.storage.stored.value.let { it.name to it.gradeScaleId })
    }

    /** The next save of another part found their name in storage and kept it, before the editor was told. */
    @Test
    fun theNameThatAnOwnSaveLetIn_isTypedOverAgain() = runTest {
        val device = openEditor()
        saveEachOf("Mine", type = device::type)
        device.storage.stored.value = device.storage.stored.value.copy(name = "Theirs")
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        pauseInTyping()
        assertEquals("Theirs", device.storage.stored.value.name)

        device.sync.report()
        pauseInTyping()

        assertEquals("Mine" to withoutGrammar, device.storage.stored.value.let { it.name to it.criteria })
        assertEquals("Mine", device.state.name)
    }

    /** The worst case: each save replaces the name on the other device at once. It ends by itself, with one name. */
    @Test
    fun twoWhoTypeInTheSameField_keepTheirTextWhileTyping_andThenAgree() = runTest {
        val here = openEditor()
        val there = openEditor()
        here.storage.onSaved = { saved -> there.pull { saved } }
        there.storage.onSaved = { saved -> here.pull { saved } }

        repeat(4) { letters ->
            here.type("Here$letters")
            advanceTimeBy(700)
            there.type("There$letters")
            advanceTimeBy(700)
            runCurrent()
            assertEquals("Here$letters" to "There$letters", here.state.name to there.state.name)
        }
        repeat(20) { pauseInTyping() }
        val names = listOf(here, there).flatMap { listOf(it.state.name, it.storage.stored.value.name) }.distinct()
        val saveCount = here.storage.saves.size + there.storage.saves.size
        repeat(20) { pauseInTyping() }

        assertEquals(1, names.size, "$names")
        assertTrue(names.single() in listOf("Here3", "There3"))
        assertTrue(saveCount <= 32, "$saveCount saves")
        assertEquals(saveCount, here.storage.saves.size + there.storage.saves.size)
    }

    /** The other teacher only looks: the field follows the one who types, with the usual note, and nothing goes back. */
    @Test
    fun whoDoesNotType_seesTheTypedNameWin() = runTest {
        val here = openEditor()
        val there = openEditor()
        there.type("Theirs")
        repeat(11) { pauseInTyping() }
        here.storage.onSaved = { saved -> there.pull { saved } }
        saveEachOf("Mine", type = here::type)
        here.pull { it.copy(name = "Theirs") }
        repeat(2) { pauseInTyping() }

        assertEquals("Mine", there.state.name)
        assertEquals(1, there.storage.saves.size)
        assertEquals(listOf(RubricPart.Name), there.notes.first().parts.toList())
        assertEquals(emptyList(), here.notes)
    }

    @Test
    fun whenOnlyTheSamePartWasChanged_thereIsNoNote() = runTest {
        val device = openEditor()
        device.type("Mine")

        device.pull { it.copy(name = "Theirs") }
        pauseInTyping()

        assertEquals("Mine", device.storage.stored.value.name)
        assertEquals(emptyList(), device.notes)
    }

    @Test
    fun theNextEditAfterwards_isSavedOnTopOfTheChange() = runTest {
        val device = openEditor()
        device.pull { it.copy(criteria = withoutGrammar, subject = "French") }
        runCurrent()

        device.type("Later")
        pauseInTyping()

        val saved = device.storage.saves.single()
        assertEquals(Triple("Later", "French", withoutGrammar), Triple(saved.name, saved.subject, saved.criteria))
    }

    /** The teacher sees the name of the other device now, so typing the old one again is a change. */
    @Test
    fun theChangeCanBeTakenBackByTyping() = runTest {
        val device = openEditor()
        device.pull { it.copy(name = "Theirs") }
        runCurrent()
        assertEquals("Theirs", device.state.name)

        device.type("Oral exam")
        pauseInTyping()

        assertEquals("Oral exam", device.storage.stored.value.name)
    }

    @Test
    fun twoOpenEditors_doNotSendTheRubricBackAndForth() = runTest {
        val here = openEditor()
        val there = openEditor()
        here.storage.onSaved = { saved -> there.pull { saved } }
        there.storage.onSaved = { saved -> here.pull { saved } }

        here.type("Here")
        pauseInTyping()
        there.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        repeat(10) { pauseInTyping() }

        assertEquals(1 to 1, here.storage.saves.size to there.storage.saves.size)
        listOf(here, there).forEach { assertEquals("Here" to withoutGrammar, it.state.name to it.state.criteria) }
    }

    @Test
    fun whileTheEditorIsBusy_theChangeWaits() = runTest {
        val device = openEditor()
        val write = CompletableDeferred<Unit>()
        device.storage.saveGates += write
        device.storage.stored.value = opened.copy(criteria = withoutGrammar)
        device.type("Typed")
        device.editor.sendCommand(EditRubricCommand.UseForEvaluation)
        runCurrent()

        device.sync.report()
        runCurrent()
        assertEquals(0, device.storage.looks)
        assertEquals("Typed", device.state.name)

        write.complete(Unit)
        runCurrent()

        assertFalse(device.state.isBusy)
        assertEquals(withoutGrammar, device.state.criteria)
        assertTrue(device.events.indexOf(EditRubricUIEvent.OpenNewEvaluation) < device.events.lastIndex)
    }

    @Test
    fun anEditorThatIsClosed_takesNothingIn() = runTest {
        val device = openEditor()
        device.type("Typed")
        device.editor.sendCommand(EditRubricCommand.Back)
        runCurrent()

        device.pull { it.copy(criteria = withoutGrammar) }
        runCurrent()

        assertEquals(listOf<EditRubricUIEvent>(EditRubricUIEvent.Closed), device.events)
        assertEquals(0, device.storage.looks)
    }

    /** The copy that could not be written waits for Back. It must not undo the change either. */
    @Test
    fun aCopyWhoseWriteFailed_isMergedToo() = runTest {
        val device = openEditor()
        device.storage.failsToSave = true
        device.type("Typed")
        pauseInTyping()
        assertEquals(SaveStatus.Failed, device.state.saveStatus)

        device.pull { it.copy(criteria = withoutGrammar) }
        pauseInTyping()
        device.storage.failsToSave = false
        device.editor.sendCommand(EditRubricCommand.Back)
        runCurrent()

        assertEquals("Typed" to withoutGrammar, device.storage.stored.value.let { it.name to it.criteria })
        assertEquals(EditRubricUIEvent.Closed, device.events.last())
    }

    @Test
    fun whenStorageCannotBeRead_theEditorKeepsItsCopy_andLooksAgainOnReturn() = runTest {
        val device = openEditor()
        device.storage.isReadable = false
        device.pull { it.copy(criteria = withoutGrammar) }
        runCurrent()
        assertEquals(opened.criteria, device.state.criteria)

        device.storage.isReadable = true
        device.editor.sendCommand(EditRubricCommand.Shown)
        runCurrent()

        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals(listOf(updated(RubricPart.Criteria)), device.notes)
    }

    /** Reports can be dropped, and the first sign-in makes none. */
    @Test
    fun shownAgain_theEditorLooksWithoutAReport_andNamesNoDevice() = runTest {
        val device = openEditor()
        device.storage.stored.value = opened.copy(criteria = withoutGrammar)

        device.editor.sendCommand(EditRubricCommand.Shown)
        runCurrent()

        assertEquals(withoutGrammar, device.state.criteria)
        assertEquals(listOf(updated(RubricPart.Criteria, device = null)), device.notes)

        device.editor.sendCommand(EditRubricCommand.Shown)
        runCurrent()
        assertEquals(1, device.notes.size)
    }

    /** Subscribed before the first read, so a change that comes while the rubric is read is not missed. */
    @Test
    fun aChangeWhileTheRubricIsRead_isNotMissed() = runTest {
        val device = Device(this)
        device.editor.sendCommand(EditRubricCommand.Load(RUBRIC_ID))

        device.pull { it.copy(criteria = withoutGrammar) }
        runCurrent()

        assertEquals(withoutGrammar, device.state.criteria)
    }

    @Test
    fun changesOfTwoDevicesInOneLook_nameNone() = runTest {
        val device = openEditor()

        device.pull("pixel") { it.copy(subject = "French") }
        device.pull("windows") { it.copy(criteria = withoutGrammar) }
        runCurrent()

        assertEquals(listOf(updated(RubricPart.Subject, RubricPart.Criteria, device = null)), device.notes)
    }

    @Test
    fun anUnknownDevice_hasNoName() = runTest {
        val device = openEditor()

        device.pull("unknown") { it.copy(subject = "French") }
        runCurrent()

        assertEquals(listOf(updated(RubricPart.Subject, device = null)), device.notes)
    }

    @Test
    fun aMergeOfThePull_isCombined_andOkConfirmsItsEntry_notAnOlderOne() = runTest {
        val sync = FakeEditorSync().apply { notices = setOf(3L) }
        val device = openEditor(sync = sync)
        sync.notices = setOf(3L, 7L)

        device.pull { it.copy(subject = "French") }
        runCurrent()

        val note = device.notes.single()
        assertEquals(updated(RubricPart.Subject).copy(isCombined = true, noticeIds = persistentSetOf(7L)), note)

        device.editor.sendCommand(EditRubricCommand.ConfirmNote(note))
        runCurrent()
        assertEquals(listOf(setOf(7L)), sync.confirmed)

        device.pull { it.copy(subject = "Latin") }
        runCurrent()
        assertEquals(updated(RubricPart.Subject), device.notes.last())
    }

    /** The pull combined only the name, where the typed one won: no note said so, so no later "OK" confirms that entry. */
    @Test
    fun anEntryFromALookWithoutANote_isNotConfirmedByALaterOne() = runTest {
        val sync = FakeEditorSync()
        val device = openEditor(sync = sync)
        device.type("Mine")
        sync.notices = setOf(7L)
        device.pull { it.copy(name = "Theirs") }
        pauseInTyping()
        assertEquals(emptyList(), device.notes)

        device.pull { it.copy(subject = "French") }
        runCurrent()

        assertEquals(listOf(updated(RubricPart.Subject)), device.notes)
        device.editor.sendCommand(EditRubricCommand.ConfirmNote(device.notes.single()))
        runCurrent()
        assertEquals(setOf(7L), sync.notices)
    }

    @Test
    fun anotherScale_isTakenWithItsLevels() = runTest {
        val device = openEditor()

        device.pull { it.copy(gradeScaleId = kmk.id, descriptors = EditorTestFixtures.storedRubricOnKmk().descriptors) }
        runCurrent()

        assertEquals(kmk, device.state.gradeScale)
        assertEquals(kmk.grades.map { it.uuid }, device.state.levels.map { it.key })
        assertTrue(RubricPart.Levels in device.notes.single().parts)
        device.type("Later")
        pauseInTyping()
        assertEquals(kmk.id, device.storage.saves.single().gradeScaleId)
    }

    @Test
    fun ownLevelsFromElsewhere_replaceTheGrades() = runTest {
        val device = openEditor()

        device.pull { it.copy(levelMode = LevelMode.Custom(customLevels), descriptors = it.descriptors.clear()) }
        runCurrent()

        assertEquals(customLevels.map { it.id }, device.state.levels.map { it.key })
        assertFalse(device.state.levelsComeFromScale)
    }

    /** Switching back to the first scale brings its texts back, also after a change from elsewhere came in between. */
    @Test
    fun textsOfTheLevelsFromBefore_stayRemembered() = runTest {
        val device = openEditor()
        device.editor.sendCommand(EditRubricCommand.SelectGradeScale(nds.id))
        pauseInTyping()

        device.pull { it.copy(subject = "French") }
        runCurrent()
        device.editor.sendCommand(EditRubricCommand.UndoScaleChange(grundschule.id))
        pauseInTyping()

        assertEquals(opened.descriptors.toSet(), device.storage.stored.value.descriptors.toSet())
        assertEquals("French", device.storage.stored.value.subject)
    }

    /** Without the scale a save leaves nothing out, so the texts of the deleted criterion are in what the editor would write. */
    @Test
    fun withADeletedScale_undoAfterTheChange_bringsTheTextsOfTheDeletedCriterionBack() = runTest {
        val withCopy = opened.copy(deletedScaleLevels = Levels.copyOf(grundschule))
        val withoutScale = MutableStateFlow(scales.filterNot { it.id == grundschule.id }.toImmutableList())
        val device = Device(this, withCopy, storedScales = withoutScale)
        device.editor.sendCommand(EditRubricCommand.Load(RUBRIC_ID))
        runCurrent()
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))

        device.pull { it.copy(subject = "French") }
        runCurrent()
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(opened.criteria))
        pauseInTyping()

        assertEquals(opened.descriptors.toSet(), device.state.descriptors.toSet())
        assertEquals(opened.descriptors.toSet(), device.storage.stored.value.descriptors.toSet())
        assertEquals("French", device.storage.stored.value.subject)
    }

    /** #372: the copy of a deleted scale's levels is made by the editor, so it must not look typed beside a typed name. */
    @Test
    fun theCopyOfADeletedScaleThatIsSavedHere_isNotTyped_soALaterScaleIsTaken() = runTest {
        val device = openEditor()
        saveEachOf("Mine", type = device::type)
        device.storedScales.value = scales.filterNot { it.id == grundschule.id }.toImmutableList()
        pauseInTyping()
        assertEquals(Levels.copyOf(grundschule), device.storage.stored.value.deletedScaleLevels)

        val onKmk = EditorTestFixtures.storedRubricOnKmk()
        device.pull { it.copy(gradeScaleId = kmk.id, descriptors = onKmk.descriptors, deletedScaleLevels = persistentListOf()) }
        pauseInTyping()

        assertEquals("Mine" to kmk, device.state.let { it.name to it.gradeScale })
        assertEquals("Mine" to kmk.id, device.storage.stored.value.let { it.name to it.gradeScaleId })
    }

    /** The other device deletes the scale: the rubric keeps a copy of its levels, which are the same ones. */
    @Test
    fun theCopyOfADeletedScale_isKept_andIsNoNewsAboutLevels() = runTest {
        val device = openEditor()
        val copy = Levels.copyOf(grundschule)
        device.storedScales.value = scales.filterNot { it.id == grundschule.id }.toImmutableList()

        device.pull { it.copy(deletedScaleLevels = copy) }
        pauseInTyping()

        assertEquals(emptyList(), device.notes)
        device.type("Later")
        pauseInTyping()
        assertEquals("Later" to copy, device.storage.stored.value.let { it.name to it.deletedScaleLevels })
    }

    @Test
    fun aTextForACriterionThatWasTakenAway_isIgnored() = runTest {
        val device = openEditor()
        val lost = opened.leafCriterionIds.first { it !in opened.copy(criteria = withoutGrammar).leafCriterionIds }
        device.pull { rubric -> rubric.copy(criteria = withoutGrammar) }
        runCurrent()

        device.editor.sendCommand(EditRubricCommand.EditDescriptor(DescriptorEdit(lost, "${grundschule.id}-1", "Late")))
        pauseInTyping()

        assertEquals(emptyList(), device.storage.saves)
    }

    @Test
    fun aTextFromElsewhere_staysBesideTheOneBeingTyped() = runTest {
        val device = openEditor()
        val (mine, theirs) = opened.descriptors.take(2)
        device.editor.sendCommand(EditRubricCommand.EditDescriptor(DescriptorEdit(mine.criterionId, mine.levelKey, "Mine")))

        device.pull { rubric ->
            rubric.copy(descriptors = rubric.descriptors.map { if (it == theirs) it.copy(text = "Theirs") else it }.toPersistentList())
        }
        pauseInTyping()

        val texts = device.storage.stored.value.descriptors.associate { (it.criterionId to it.levelKey) to it.text }
        assertEquals("Mine", texts[mine.criterionId to mine.levelKey])
        assertEquals("Theirs", texts[theirs.criterionId to theirs.levelKey])
        assertEquals(listOf(updated(RubricPart.Descriptors).copy(isCombined = true)), device.notes)
    }

    @Test
    fun withTheReleaseSwitchOff_nothingAsksSync_andNothingIsReadAgain() = runTest {
        val sync = FakeEditorSync(isOn = false)
        val device = openEditor(sync = sync)

        device.pull { it.copy(criteria = withoutGrammar) }
        device.editor.sendCommand(EditRubricCommand.Shown)
        pauseInTyping()

        assertEquals(0 to 0, sync.calls to device.storage.looks)
        assertEquals(opened.criteria, device.state.criteria)
        assertEquals(emptyList(), device.events)
    }
}
