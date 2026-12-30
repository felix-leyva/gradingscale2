package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubricOnKmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A criterion that was removed here comes back with the tree of another device (#377). The editor still has its texts and shows
 * them, so they have to be stored too, also over the text from before an own rewording (#382).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReturnedCriterionTextsTest {
    private val gappy = storedRubric().withGap(null)

    /** The other device renamed a criterion, so its tree wins and brings Grammar back, without the text in the gap. */
    private val returned = gappy.copy(
        criteria = oralExam.map { if (it.id == "exec") it.copy(name = "Theirs") else it }.toPersistentList(),
    )

    /** The same with the text that Grammar had when the editor was opened. */
    private val back = storedRubric().copy(criteria = returned.criteria)

    /** [returned] is null if the criterion comes back without an entry. */
    private data class DeletedScaleCase(
        val written: String?,
        val returned: String?,
        val expected: String,
        val hasLookBetween: Boolean = false,
    )

    @Test
    fun theTextOnTheReturnedCriterion_isStored_once() = runTest {
        val device = openWithoutGrammar()

        device.pull { returned }
        runCurrent()
        assertEquals("new", device.shownText())
        assertEquals(SaveStatus.Pending, device.state.saveStatus)
        pauseInTyping()

        assertEquals(returned.criteria to returned.criteria, device.state.criteria to device.storage.stored.value.criteria)
        device.assertDescriptors(returned.withGap("new"))
        assertEquals(2, device.storage.saves.size)
        assertEquals(SaveStatus.Saved, device.state.saveStatus)

        device.editor.sendCommand(EditRubricCommand.Shown)
        pauseInTyping()
        assertEquals(2, device.storage.saves.size)
        val note = OtherDeviceNote(
            deviceName = "Windows",
            parts = persistentSetOf(RubricPart.Criteria, RubricPart.Descriptors),
            isCombined = false,
            noticeIds = persistentSetOf(),
        )
        assertEquals(listOf(note), device.notes)
    }

    /**
     * Also the accepted limit: the same state arises when the other device removed these texts by making the criterion a parent
     * and a leaf again. The editor cannot tell a removed entry from a text that was never sent, so it keeps the text.
     */
    @Test
    fun aCriterionThatWasSplitHere_andReturnsWithoutItsTexts_keepsThem() = runTest {
        val device = openEditor()
        val halves = listOf("first", "second").map { Criterion(id = it, name = it, weight = 0.5) }.toPersistentList()
        val split = oralExam.map { if (it.id == "exec") it.copy(subCriteria = halves) else it }.toPersistentList()
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(split))
        endOfTyping()

        device.pull { storedRubric().let { it.copy(descriptors = it.descriptors.removingAll { text -> text.criterionId == "exec" }) } }
        pauseInTyping()

        assertEquals(oralExam to oralExam, device.state.criteria to device.storage.stored.value.criteria)
        device.assertDescriptors(storedRubric())
        assertEquals(2, device.storage.saves.size)
    }

    @Test
    fun theWaitingCopy_getsTheTextToo() = runTest {
        val device = openWithoutGrammar()
        device.type("Mine")

        device.pull { it.withTreeAndTextsOf(returned) }
        pauseInTyping()

        assertEquals("Mine" to "Mine", device.state.name to device.storage.saves.last().name)
        device.assertDescriptors(returned.withGap("new"))
        assertEquals(2, device.storage.saves.size)
    }

    @Test
    fun backRightAfterTheChange_storesTheText() = runTest {
        val device = openWithoutGrammar()
        device.pull { returned }
        runCurrent()

        device.editor.sendCommand(EditRubricCommand.Back)
        runCurrent()

        assertEquals("new", device.storedText())
        assertEquals(EditRubricUIEvent.Closed, device.events.last())
    }

    /** A cleared text has an empty entry, so it is as much a decision as another wording. */
    @Test
    fun aTextThatTheOtherDeviceClearedOrWrote_isNotReplaced() = runTest {
        listOf("", "Theirs").forEach { theirs ->
            val device = openWithoutGrammar()

            device.pull { returned.withGap(theirs) }
            pauseInTyping()

            assertEquals(theirs to theirs, device.shownText() to device.storedText())
            assertEquals(1, device.storage.saves.size, "after \"$theirs\"")
        }
    }

    @Test
    fun aSecondChangeBeforeTheWrite_keepsTheText() = runTest {
        val device = openWithoutGrammar()
        device.pull { returned }
        advanceTimeBy(200)

        device.pull { it.copy(subject = "French") }
        pauseInTyping()

        assertEquals("French", device.storage.saves.last().subject)
        assertEquals("new" to "new", device.shownText() to device.storedText())
        assertEquals(2, device.storage.saves.size)
    }

    @Test
    fun aSecondChangeThatRemovesTheCriterionAgain_leavesNoTextBehind() = runTest {
        val device = openWithoutGrammar()
        val withoutAgain = device.storage.stored.value
        device.pull { returned }
        advanceTimeBy(200)

        device.pull { withoutAgain }
        repeat(2) {
            pauseInTyping()
            val stored = device.storage.stored.value
            assertEquals(withoutGrammar to withoutGrammar, device.state.criteria to stored.criteria)
            assertEquals(emptyList(), stored.descriptors.filter { it.criterionId == "accents" })
        }
    }

    /** The draft also remembers the texts of the scale from before. They belong to no level now. */
    @Test
    fun textsOfOtherLevels_areNotStored() = runTest {
        val level = kmk.grades.first().uuid
        val theirs = storedRubricOnKmk().withText("accents", level, null)
        val device = openEditor()
        device.editor.sendCommand(EditRubricCommand.SelectGradeScale(kmk.id))
        device.write("new", level)
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        endOfTyping()

        device.pull { theirs }
        pauseInTyping()

        val stored = device.storage.stored.value.descriptors
        assertEquals(theirs.withText("accents", level, "new").descriptors.toSet(), stored.toSet())
        assertEquals(emptyList(), stored.filter { it.levelKey.startsWith("grundschule-") })
        assertEquals("new", device.shownText(level))
    }

    @Test
    fun withADeletedScale_theTextIsStoredOnce_andTheCopyOfItsLevelsStays() = runTest {
        val copy = Levels.copyOf(grundschule)
        val device = openWithoutGrammarAndScale()

        device.pull { returned.copy(deletedScaleLevels = copy) }
        pauseInTyping()

        assertEquals("new" to "new", device.shownText() to device.storedText())
        assertEquals(copy, device.storage.stored.value.deletedScaleLevels)
        val saveCount = device.storage.saves.size
        device.editor.sendCommand(EditRubricCommand.Shown)
        pauseInTyping()
        assertEquals(2 to 2, saveCount to device.storage.saves.size)
    }

    /** Only the draft remembers the texts of Grammar. They are not missing in storage. */
    @Test
    fun withADeletedScale_textsOfACriterionThatStaysRemoved_causeNoSave() = runTest {
        val device = openWithoutGrammarAndScale()

        device.pull { it.withTreeAndTextsOf(gappy.copy(criteria = withoutGrammar)).copy(subject = "French") }
        pauseInTyping()

        assertEquals(listOf(persistentSetOf(RubricPart.Subject)), device.notes.map { it.parts })
        assertEquals(1, device.storage.saves.size)
    }

    /** The name is being typed, the restored text is not. */
    @Test
    fun theRestoredText_doesNotLookTyped() = runTest {
        val device = openWithoutGrammar()
        device.type("Mine")
        pauseInTyping()
        device.pull { it.withTreeAndTextsOf(returned) }
        pauseInTyping()
        assertEquals("new", device.storedText())
        val saveCount = device.storage.saves.size

        device.pull { it.withGap("Theirs") }
        pauseInTyping()

        assertEquals("Theirs" to "Theirs", device.shownText() to device.storedText())
        assertEquals(saveCount, device.storage.saves.size)
    }

    /** The save of the name found the other tree in storage and kept it. Only the report shows it here. */
    @Test
    fun aTreeThatAnOwnSaveLetIn_getsTheTextWithTheReport() = runTest {
        val device = openWithoutGrammar()
        device.storage.stored.value = returned
        device.type("Mine")
        pauseInTyping()
        assertEquals(withoutGrammar to returned.criteria, device.state.criteria to device.storage.stored.value.criteria)

        device.sync.report()
        pauseInTyping()

        assertEquals("Mine" to returned.criteria, device.storage.stored.value.let { it.name to it.criteria })
        assertEquals("Mine" to returned.criteria, device.state.let { it.name to it.criteria })
        device.assertDescriptors(returned.withGap("new"))
    }

    @Test
    fun aCopyWhoseWriteFailed_getsTheTextToo_andStaysNotSaved() = runTest {
        val device = openWithoutGrammar()
        device.storage.failsToSave = true
        device.type("Mine")
        pauseInTyping()

        device.pull { it.withTreeAndTextsOf(returned) }
        runCurrent()
        assertEquals("new" to SaveStatus.Failed, device.shownText() to device.state.saveStatus)
        device.storage.failsToSave = false
        device.editor.sendCommand(EditRubricCommand.Back)
        runCurrent()

        assertEquals("Mine", device.storage.stored.value.name)
        device.assertDescriptors(returned.withGap("new"))
    }

    /** Each remembers another text for the same cell. The later write wins, and the other editor does not answer it. */
    @Test
    fun twoEditorsWithDifferentTexts_agreeAfterOneSaveEach() = runTest {
        val here = openWithoutGrammar(text = "a")
        val there = openWithoutGrammar(text = "b")
        here.storage.onSaved = { saved -> there.pull { saved } }
        there.storage.onSaved = { saved -> here.pull { saved } }

        listOf(here, there).forEach { device -> device.pull { returned } }
        repeat(10) { pauseInTyping() }

        val texts = listOf(here, there).flatMap { listOf(it.shownText(), it.storedText()) }
        assertEquals(listOf<String?>("b", "b", "b", "b"), texts)
        assertEquals(2 to 2, here.storage.saves.size to there.storage.saves.size)
    }

    /** #382: the entry is the text from before the own rewording, so it is no decision of the other device. */
    @Test
    fun theTextFromBeforeTheOwnRewording_isReplaced_once() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())

        device.pull { back }
        runCurrent()
        assertEquals("new", device.shownText())
        pauseInTyping()

        assertEquals(back.criteria to back.criteria, device.state.criteria to device.storage.stored.value.criteria)
        device.assertDescriptors(back.withGap("new"))
        assertEquals(2, device.storage.saves.size)
        assertEquals(SaveStatus.Saved, device.state.saveStatus)

        device.editor.sendCommand(EditRubricCommand.Shown)
        pauseInTyping()
        assertEquals(2, device.storage.saves.size)
    }

    @Test
    fun anotherTextOfTheOtherDevice_standsOverTheOwnRewording() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())

        device.pull { back.withGap("Theirs") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("Theirs"))
        assertEquals(1, device.storage.saves.size)
    }

    @Test
    fun aTextThatWasClearedHere_staysCleared() = runTest {
        val device = openWithoutGrammar(text = "", rubric = storedRubric())

        device.pull { back }
        pauseInTyping()

        device.assertDescriptors(back.withGap(""))
        assertEquals(2, device.storage.saves.size)
    }

    /** The other device had received the first wording, which was never in the rubric as it was opened. */
    @Test
    fun aTextThatWasFirstWrittenInThisEditor_isReplacedToo() = runTest {
        val device = openEditor(gappy)
        writeAndWait(device, "new1")
        writeAndWait(device, "new2")
        removeGrammarAndWait(device)

        device.pull { returned.withGap("new1") }
        pauseInTyping()

        device.assertDescriptors(returned.withGap("new2"))
    }

    @Test
    fun aSecondChangeBeforeTheWrite_keepsTheRewording() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())
        device.pull { back }
        advanceTimeBy(200)

        device.pull { it.copy(subject = "French") }
        pauseInTyping()

        assertEquals("French", device.storage.stored.value.subject)
        device.assertDescriptors(back.withGap("new"))
        assertEquals(2, device.storage.saves.size)
    }

    @Test
    fun aCriterionThatReturnsTwice_keepsTheRewording() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())
        device.pull { back }
        endOfTyping()
        removeGrammarAndWait(device)
        assertEquals(withoutGrammar, device.storage.stored.value.criteria)

        device.pull { back }
        pauseInTyping()

        device.assertDescriptors(back.withGap("new"))
    }

    @Test
    fun aRewordingOfTheTextOfTheOtherDevice_isKept() = runTest {
        val device = openEditor()
        device.pull { it.withGap("Theirs") }
        writeAndWait(device, "new")
        removeGrammarAndWait(device)

        device.pull { back.withGap("Theirs") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("new"))
    }

    @Test
    fun aNewerTextOfTheOtherDevice_standsOverItsFormerOne() = runTest {
        val device = openEditor()
        device.pull { it.withGap("Theirs") }
        endOfTyping()
        removeGrammarAndWait(device)

        device.pull { back.withGap("Third") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("Third"))
    }

    /** Only a criterion that was gone here has remembered texts. While it is graded, the merge knows both sides. */
    @Test
    fun whileTheCriterionIsGraded_theOtherDeviceMayGoBackToTheOldText_orRemoveIt() = runTest {
        listOf(OLD, null).forEach { theirs ->
            val device = openEditor()
            writeAndWait(device, "new")

            device.pull { it.withGap(theirs) }
            pauseInTyping()

            device.assertDescriptors(storedRubric().withGap(theirs))
            assertEquals(1, device.storage.saves.size, "after $theirs")
        }
    }

    /** The other text was overruled here before, so it is no news when it comes back. */
    @Test
    fun aTextThatLostAgainstTyping_doesNotReplaceTheTypedOne() = runTest {
        val device = openEditor()
        device.write("mine")
        pauseInTyping()
        device.pull { it.withGap("Theirs") }
        pauseInTyping()
        assertEquals("mine" to "mine", device.shownText() to device.storedText())
        removeGrammarAndWait(device)

        device.pull { back.withGap("Theirs") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("mine"))
    }

    /** The first text was replaced over there, so having it again is a change made there. */
    @Test
    fun aTextThatTheOtherDeviceWentBackTo_stands() = runTest {
        val device = openEditor()
        listOf("T1", "T2").forEach { theirs ->
            device.pull { it.withGap(theirs) }
            pauseInTyping()
        }
        writeAndWait(device, "new")
        removeGrammarAndWait(device)

        device.pull { back.withGap("T1") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("T1"))
    }

    @Test
    fun undoAfterAnotherChange_bringsTheRewordingBack() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())
        device.pull { it.copy(subject = "French") }
        pauseInTyping()

        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(oralExam))
        pauseInTyping()

        device.assertDescriptors(storedRubric().withGap("new"))
    }

    /** With and without a look in between, which moves the base to a rubric without the texts of Grammar. */
    @Test
    fun withADeletedScale_theSameTextWins_onScreenAndInStorage() = runTest {
        val cases = listOf(
            DeletedScaleCase(written = "new", returned = OLD, expected = "new"),
            DeletedScaleCase(written = "new", returned = "Theirs", expected = "Theirs"),
            DeletedScaleCase(written = "new", returned = "", expected = ""),
            DeletedScaleCase(written = null, returned = null, expected = OLD),
        )
        cases.flatMap { listOf(it, it.copy(hasLookBetween = true)) }.forEach { case ->
            val device = openWithoutGrammarAndScale(case.written, storedRubric())
            if (case.hasLookBetween) pullOnlyTheSubject(device)

            device.pull { back.withGap(case.returned).copy(deletedScaleLevels = it.deletedScaleLevels) }
            pauseInTyping()

            assertEquals(case.expected to case.expected, device.shownText() to device.storedText(), "$case")
            device.assertDescriptors(back.withGap(case.expected))
        }
    }

    @Test
    fun twoEditorsOfWhichOneReworded_agreeOnTheRewording() = runTest {
        assertEquals(2 to 1, savesOfTwoEditors(here = "new", there = null, expected = "new"))
    }

    @Test
    fun twoEditorsThatBothReworded_agreeOnTheLaterOne() = runTest {
        assertEquals(2 to 2, savesOfTwoEditors(here = "a", there = "b", expected = "b"))
    }

    @Test
    fun aTreeThatAnOwnSaveLetIn_getsTheRewordingWithTheReport() = runTest {
        val device = openWithoutGrammar(rubric = storedRubric())
        device.storage.stored.value = back
        device.type("Mine")
        pauseInTyping()
        assertEquals(withoutGrammar to back.criteria, device.state.criteria to device.storage.stored.value.criteria)

        device.sync.report()
        pauseInTyping()

        assertEquals("Mine" to back.criteria, device.storage.stored.value.let { it.name to it.criteria })
        device.assertDescriptors(back.withGap("new"))
    }

    /** The removal won the first time, so the text of the other device was never shown here and is still news. */
    @Test
    fun aTextThatCameWhileTheRemovalWon_isStillNews() = runTest {
        assertEquals("Theirs" to "Theirs", textsAfterTheRemovalWonOnce("Theirs"))
    }

    @Test
    fun theOldText_isNoNews_alsoAfterTheRemovalWon() = runTest {
        assertEquals("new" to "new", textsAfterTheRemovalWonOnce(OLD))
    }

    @Test
    fun aTextThatCameWhileTheRemovalCouldNotBeSaved_isStillNews() = runTest {
        val device = openEditor()
        writeAndWait(device, "new")
        device.storage.failsToSave = true
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        endOfTyping()
        assertEquals(SaveStatus.Failed, device.state.saveStatus)
        device.pull { back.withGap("Theirs") }
        pauseInTyping()
        assertEquals(withoutGrammar, device.state.criteria)
        device.storage.failsToSave = false
        device.editor.sendCommand(EditRubricCommand.Shown)
        pauseInTyping()
        assertEquals(withoutGrammar, device.storage.stored.value.criteria)
        endOfTyping()

        device.pull { back.withGap("Theirs") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("Theirs"))
    }

    /**
     * The accepted limit: the auto-save also stores what is only on the way, here an empty text. If the other device sets exactly
     * that, it cannot be told from the own one that was uploaded.
     */
    @Test
    fun aTextThatWasSavedHereOnTheWay_isNoNews() = runTest {
        val device = openEditor()
        writeAndWait(device, "")
        writeAndWait(device, "new")
        removeGrammarAndWait(device)

        device.pull { back.withGap("") }
        pauseInTyping()

        device.assertDescriptors(back.withGap("new"))
    }

    /** Written in an earlier session: a missing entry may mean that the other device never had it. */
    @Test
    fun aTextFromAnEarlierSession_isKeptWhenTheCriterionReturnsWithoutIt() = runTest {
        val earlier = openEditor(gappy)
        writeAndWait(earlier, "FRESH")
        val device = openEditor(earlier.storage.stored.value)
        removeGrammarAndWait(device)

        device.pull { returned }
        pauseInTyping()

        device.assertDescriptors(returned.withGap("FRESH"))
    }

    /** The first change comes while the removal still counts as typing, the second one long after. */
    private fun TestScope.textsAfterTheRemovalWonOnce(theirs: String): Pair<String?, String?> {
        val device = openEditor()
        writeAndWait(device, "new")
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        pauseInTyping()
        device.pull { back.withGap(theirs) }
        endOfTyping()
        assertEquals(withoutGrammar to withoutGrammar, device.state.criteria to device.storage.stored.value.criteria)

        device.pull { back.withGap(theirs) }
        pauseInTyping()

        assertEquals(back.criteria to back.criteria, device.state.criteria to device.storage.stored.value.criteria)
        return device.shownText() to device.storedText()
    }

    private fun TestScope.savesOfTwoEditors(here: String?, there: String?, expected: String): Pair<Int, Int> {
        val devices = listOf(here, there).map { openWithoutGrammar(text = it, rubric = storedRubric()) }
        val (first, second) = devices
        first.storage.onSaved = { saved -> second.pull { saved } }
        second.storage.onSaved = { saved -> first.pull { saved } }

        devices.forEach { device -> device.pull { back } }
        repeat(10) { pauseInTyping() }

        devices.forEach { it.assertDescriptors(back.withGap(expected)) }
        return first.storage.saves.size to second.storage.saves.size
    }

    /** Real storage has no texts of a criterion that is not graded. */
    private fun TestScope.pullOnlyTheSubject(device: EditorDevice) {
        device.pull { stored ->
            val graded = stored.descriptors.removingAll { it.criterionId !in stored.leafCriterionIds }
            stored.copy(subject = "French", descriptors = graded)
        }
        pauseInTyping()
    }

    /** [text] was written into the gap and saved together with the removal of its criterion, so storage never had it. */
    private fun TestScope.openWithoutGrammar(text: String? = "new", rubric: Rubric = gappy): EditorDevice =
        openEditor(rubric).also { removeGrammar(it, text) }

    private fun TestScope.openWithoutGrammarAndScale(text: String? = "new", rubric: Rubric = gappy): EditorDevice = openEditor(
        rubric = rubric.copy(deletedScaleLevels = Levels.copyOf(grundschule)),
        storedScales = scales.filterNot { it.id == grundschule.id }.toImmutableList(),
    ).also { removeGrammar(it, text) }

    private fun TestScope.removeGrammar(device: EditorDevice, text: String?) {
        text?.let { device.write(it) }
        removeGrammarAndWait(device)
        assertEquals(listOf(withoutGrammar), device.storage.saves.map { it.criteria })
    }

    private fun TestScope.removeGrammarAndWait(device: EditorDevice) {
        device.editor.sendCommand(EditRubricCommand.UpdateCriteria(withoutGrammar))
        endOfTyping()
    }

    private fun TestScope.writeAndWait(device: EditorDevice, text: String) {
        device.write(text)
        endOfTyping()
    }

    /** Saved, and so long ago that a tree from elsewhere wins again (#372). */
    private fun TestScope.endOfTyping() {
        pauseInTyping()
        advanceTimeBy(5_000)
        runCurrent()
    }

    private fun EditorDevice.write(text: String, level: String = GAP_LEVEL) =
        editor.sendCommand(EditRubricCommand.EditDescriptor(DescriptorEdit("accents", level, text)))

    private fun EditorDevice.shownText(level: String = GAP_LEVEL): String? = state.descriptors.textOf(level)

    private fun EditorDevice.storedText(): String? = storage.stored.value.descriptors.textOf(GAP_LEVEL)

    private fun List<Descriptor>.textOf(level: String): String? =
        singleOrNull { it.criterionId == "accents" && it.levelKey == level }?.text

    /** On screen and in storage, in any order. */
    private fun EditorDevice.assertDescriptors(expected: Rubric) {
        assertEquals(expected.descriptors.toSet(), state.descriptors.toSet(), "on screen")
        assertEquals(expected.descriptors.toSet(), storage.stored.value.descriptors.toSet(), "in storage")
    }

    private fun Rubric.withTreeAndTextsOf(other: Rubric): Rubric = copy(criteria = other.criteria, descriptors = other.descriptors)

    private fun Rubric.withGap(text: String?): Rubric = withText("accents", GAP_LEVEL, text)

    /** Without an entry if [text] is null. */
    private fun Rubric.withText(criterionId: String, level: String, text: String?): Rubric {
        val others = descriptors.removingAll { it.criterionId == criterionId && it.levelKey == level }
        val own = text?.let { Descriptor(rubricId = id, criterionId = criterionId, levelKey = level, text = it) }
        return copy(descriptors = others.addingAll(listOfNotNull(own)))
    }

    private companion object {
        const val GAP_LEVEL = "grundschule-1"

        /** What [storedRubric] has in the gap. */
        const val OLD = "accents 1"
    }
}
