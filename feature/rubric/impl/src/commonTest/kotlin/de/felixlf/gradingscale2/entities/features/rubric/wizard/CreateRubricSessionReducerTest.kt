package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.gradeKey
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.invalidLevels
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.writtenSession
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelPreset
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateRubricSessionReducerTest {
    private val oralExamLeafCount = WizardTestFixtures.leafIds.size
    private val leavesWithoutExec = WizardTestFixtures.leafIds.filter { it != "exec" }.flatMap { leaf -> (1..6).map { leaf to it } }.toSet()

    private fun reduce(
        session: CreateRubricSession,
        command: CreateRubricCommand,
        scale: GradeScale? = grundschule,
    ): ReduceResult = CreateRubricSessionReducer.reduce(session, command, scales, scale)

    private fun reduceScales(session: CreateRubricSession, source: GradeScaleSource): CreateRubricSession =
        CreateRubricSessionReducer.reduceScales(session, source).also { assertNull(it.effect) }.session

    private fun at(step: WizardStep, levels: LevelsDraft = LevelsDraft()) =
        writtenSession(step).let { it.copy(draft = it.draft.copy(levels = levels)) }

    @Test
    fun reduce_nextAdvancesOneStepAndBlocksOnInvalidLevels() {
        assertEquals(WizardStep.Criteria, reduce(CreateRubricSession.Initial, CreateRubricCommand.Next).session.step)
        assertEquals(WizardStep.Descriptors, reduce(at(WizardStep.Levels), CreateRubricCommand.Next).session.step)
        val blocked = reduce(at(WizardStep.Levels, invalidLevels), CreateRubricCommand.Next)
        assertEquals(WizardStep.Levels, blocked.session.step)
        assertNull(blocked.effect)
    }

    @Test
    fun reduce_nextOnBasicsWithoutScaleStays() {
        assertEquals(WizardStep.Basics, reduce(CreateRubricSession.Initial, CreateRubricCommand.Next, scale = null).session.step)
    }

    @Test
    fun reduce_nextOnReviewSavesOrJumpsBackToLevels() {
        val saved = reduce(at(WizardStep.Review), CreateRubricCommand.Next)
        assertEquals(WizardEffect.Save(isDraft = false, gradeScale = grundschule), saved.effect)
        assertTrue(saved.session.isSaving)
        assertEquals(WizardStep.Review, saved.session.step)

        val invalid = reduce(at(WizardStep.Review, invalidLevels), CreateRubricCommand.Next)
        assertEquals(WizardStep.Levels, invalid.session.step)
        assertNull(invalid.effect)
        assertFalse(invalid.session.isSaving)
    }

    @Test
    fun reduce_goToStepForwardBlockedBackAllowed() {
        assertEquals(WizardStep.Basics, reduce(at(WizardStep.Review), CreateRubricCommand.GoToStep(WizardStep.Basics)).session.step)
        assertEquals(WizardStep.Review, reduce(at(WizardStep.Basics), CreateRubricCommand.GoToStep(WizardStep.Review)).session.step)
        val blocked = reduce(at(WizardStep.Basics, invalidLevels), CreateRubricCommand.GoToStep(WizardStep.Descriptors))
        assertEquals(WizardStep.Basics, blocked.session.step)
        assertEquals(
            WizardStep.Basics,
            reduce(at(WizardStep.Basics), CreateRubricCommand.GoToStep(WizardStep.Levels), scale = null).session.step,
        )
    }

    @Test
    fun reduce_fillInJumpsToDescriptorsAndFocusesFirstEmptyCell() {
        val session = writtenSession(missing = setOf("structure" to 6, "structure" to 5, "exec" to 1))
        val result = reduce(session, CreateRubricCommand.FillIn)
        assertEquals(WizardStep.Descriptors, result.session.step)
        assertEquals(WizardEffect.FocusDescriptor(DescriptorCell("structure", gradeKey(5))), result.effect)
    }

    @Test
    fun reduce_fillInWithoutEmptyCellsOrScaleIsNoOp() {
        val complete = writtenSession()
        assertEquals(ReduceResult(complete), reduce(complete, CreateRubricCommand.FillIn))
        val missing = writtenSession(missing = setOf("exec" to 1))
        assertEquals(ReduceResult(missing), reduce(missing, CreateRubricCommand.FillIn, scale = null))
    }

    @Test
    fun reduce_fillInWithInvalidLevelsStays() {
        val session = writtenSession(missing = setOf("exec" to 1)).let { it.copy(draft = it.draft.copy(levels = invalidLevels)) }
        assertEquals(ReduceResult(session), reduce(session, CreateRubricCommand.FillIn))
    }

    @Test
    fun reduce_requestCloseClosesPristineAndAsksWhenDirty() {
        assertEquals(WizardEffect.Close, reduce(CreateRubricSession.Initial, CreateRubricCommand.RequestClose).effect)
        val dirty = reduce(at(WizardStep.Criteria), CreateRubricCommand.RequestClose)
        assertTrue(dirty.session.isLeaveDialogOpen)
        assertNull(dirty.effect)
    }

    @Test
    fun reduce_keepEditingAndDiscard() {
        val open = at(WizardStep.Criteria).copy(isLeaveDialogOpen = true)
        assertEquals(ReduceResult(open.copy(isLeaveDialogOpen = false)), reduce(open, CreateRubricCommand.KeepEditing))
        assertEquals(ReduceResult(open.copy(isLeaveDialogOpen = false), WizardEffect.Close), reduce(open, CreateRubricCommand.Discard))
    }

    @Test
    fun reduce_saveDraftClosesDialogAndNeedsScale() {
        val open = at(WizardStep.Criteria, invalidLevels).copy(isLeaveDialogOpen = true)
        val saved = reduce(open, CreateRubricCommand.SaveDraft)
        assertEquals(WizardEffect.Save(isDraft = true, gradeScale = grundschule), saved.effect)
        assertFalse(saved.session.isLeaveDialogOpen)
        assertTrue(saved.session.isSaving)
        assertEquals(ReduceResult(open), reduce(open, CreateRubricCommand.SaveDraft, scale = null))
    }

    @Test
    fun reduce_everyCommandIgnoredWhileSaving() {
        val saving = at(WizardStep.Review).copy(isSaving = true, isLeaveDialogOpen = true)
        val commands = listOf(
            CreateRubricCommand.SetName("x"),
            CreateRubricCommand.Next,
            CreateRubricCommand.Back,
            CreateRubricCommand.SaveDraft,
            CreateRubricCommand.Discard,
            CreateRubricCommand.KeepEditing,
            CreateRubricCommand.GoToStep(WizardStep.Basics),
            CreateRubricCommand.SelectGradeScale(kmk.id),
        )
        commands.forEach { command -> assertEquals(ReduceResult(saving), reduce(saving, command), "$command") }
    }

    @Test
    fun reduce_backGoesOneStepBack() {
        WizardStep.entries.drop(1).forEach { step ->
            assertEquals(WizardStepNavigator.previous(step), reduce(at(step), CreateRubricCommand.Back).session.step, "$step")
        }
    }

    @Test
    fun reduce_backOnBasicsActsLikeClose() {
        assertEquals(WizardEffect.Close, reduce(CreateRubricSession.Initial, CreateRubricCommand.Back).effect)
        val dirty = reduce(at(WizardStep.Basics), CreateRubricCommand.Back)
        assertTrue(dirty.session.isLeaveDialogOpen)
        assertNull(dirty.effect)
    }

    @Test
    fun reduce_backWhileDialogOpenOnlyClosesIt() {
        val open = at(WizardStep.Levels).copy(isLeaveDialogOpen = true)
        assertEquals(ReduceResult(open.copy(isLeaveDialogOpen = false)), reduce(open, CreateRubricCommand.Back))
    }

    @Test
    fun reduce_autoSuggestionKeepsWizardPristine() {
        val suggestion = LevelsDraft().withSuggestion(kmk, LevelsTestFixtures.names::presetLabel)
        val suggested = reduce(CreateRubricSession.Initial, CreateRubricCommand.UpdateLevels(suggestion), scale = kmk).session
        assertEquals(WizardEffect.Close, reduce(suggested, CreateRubricCommand.RequestClose, scale = kmk).effect)

        val named = reduce(suggested, CreateRubricCommand.SetName("Essay"), scale = kmk).session
        assertTrue(reduce(named, CreateRubricCommand.RequestClose, scale = kmk).session.isLeaveDialogOpen)

        val renamed = suggestion.copy(
            customLevels = suggestion.customLevels?.let { it.replacingAt(0, it[0].copy(name = "Top")) },
            suggestedForScaleId = null,
        )
        val edited = reduce(suggested, CreateRubricCommand.UpdateLevels(renamed), scale = kmk).session
        assertTrue(reduce(edited, CreateRubricCommand.RequestClose, scale = kmk).session.isLeaveDialogOpen)
    }

    @Test
    fun reduce_firstInputFixesTheEffectiveScale() {
        val inputs = listOf(
            CreateRubricCommand.SetName("Essay"),
            CreateRubricCommand.SetSubject("Spanish"),
            CreateRubricCommand.UpdateCriteria(oralExam),
            CreateRubricCommand.UpdateLevels(invalidLevels),
            CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(1), "Fluent")),
        )
        inputs.forEach { command ->
            val start = CreateRubricSession.Initial.let {
                if (command is CreateRubricCommand.EditDescriptor) it.copy(draft = it.draft.withCriteria(oralExam)) else it
            }
            assertEquals(kmk, reduce(start, command, scale = kmk).session.fixedScale, "$command")
            assertNull(reduce(start, command, scale = null).session.fixedScale, "$command without a scale")
        }
    }

    @Test
    fun reduce_nothingEnteredFixesNoScale() {
        val suggestion = LevelsDraft().withSuggestion(kmk, LevelsTestFixtures.names::presetLabel)
        val commands = listOf(
            CreateRubricCommand.Next,
            CreateRubricCommand.SetName(""),
            CreateRubricCommand.UpdateLevels(suggestion),
            CreateRubricCommand.RequestClose,
        )
        commands.forEach { command ->
            assertNull(reduce(CreateRubricSession.Initial, command, scale = kmk).session.fixedScale, "$command")
        }
    }

    @Test
    fun reduce_selectGradeScaleFixesTheSelectedOne() {
        assertEquals(kmk, reduce(CreateRubricSession.Initial, CreateRubricCommand.SelectGradeScale(kmk.id)).session.fixedScale)
        val fixed = CreateRubricSession.Initial.copy(fixedScale = grundschule)
        assertEquals(kmk, reduce(fixed, CreateRubricCommand.SelectGradeScale(kmk.id)).session.fixedScale)
    }

    @Test
    fun reduce_selectGradeScaleWithoutLevelsRemembersTheScaleOfTheDescriptors() {
        val session = writtenSession(WizardStep.Basics).copy(fixedScale = grundschule)
        val picked = reduce(session, CreateRubricCommand.SelectGradeScale(kmk.id)).session
        assertEquals(grundschule, picked.carryOverFrom)
        assertEquals(session.draft.rubric.descriptors, picked.draft.rubric.descriptors)

        // Another pick before the suggestion: the texts are still on Grundschule, not on KMK.
        val pickedAgain = reduce(picked, CreateRubricCommand.SelectGradeScale(nds.id), scale = kmk).session
        assertNull(pickedAgain.carryOverFrom)
        assertEquals("exec 2", pickedAgain.draft.rubric.descriptors.single { it.criterionId == "exec" && it.levelKey == "nds-2" }.text)

        val suggestion = picked.draft.levels.withSuggestion(kmk, LevelsTestFixtures.names::presetLabel)
        val suggested = reduce(picked, CreateRubricCommand.UpdateLevels(suggestion), scale = kmk).session
        assertNull(suggested.carryOverFrom)
        val onTopLevel = suggested.draft.rubric.descriptors.single { it.criterionId == "exec" && it.levelKey == "L1" }.text
        assertEquals("exec 1\n\nexec 2", onTopLevel)
    }

    private fun presetOf(preset: LevelPreset) = LevelsDraft(
        modeChoice = LevelModeChoice.Custom,
        customLevels = Levels.preset(grundschule, preset, LevelsTestFixtures.names::presetLabel),
    )

    private fun updateLevels(session: CreateRubricSession, levels: LevelsDraft) = reduce(session, CreateRubricCommand.UpdateLevels(levels))

    /** Only the first of the two commands of a scale with many grades leaves the texts where they are, so it says nothing. */
    @Test
    fun reduce_scaleWithManyGrades_announcesTheJoinedTextsOnce() {
        val session = writtenSession(WizardStep.Basics)
        val picked = reduce(session, CreateRubricCommand.SelectGradeScale(kmk.id))
        assertNull(picked.effect)

        val suggestion = picked.session.draft.levels.withSuggestion(kmk, LevelsTestFixtures.names::presetLabel)
        val suggested = reduce(picked.session, CreateRubricCommand.UpdateLevels(suggestion), scale = kmk)

        assertEquals(
            WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsJoined(2 * oralExamLeafCount)),
            suggested.effect,
        )
    }

    @Test
    fun reduce_copiedTextsAndNoTexts_areNotAnnounced() {
        assertNull(reduce(writtenSession(WizardStep.Basics), CreateRubricCommand.SelectGradeScale(nds.id)).effect)
        assertNull(reduce(CreateRubricSession.Initial, CreateRubricCommand.SelectGradeScale(nds.id)).effect)
        assertNull(updateLevels(CreateRubricSession.Initial, presetOf(LevelPreset.THREE)).effect)
    }

    @Test
    fun reduce_scaleChosenAgain_announcesThatTheTextsAreBack() {
        val onNds = reduce(writtenSession(WizardStep.Basics), CreateRubricCommand.SelectGradeScale(nds.id)).session

        val back = reduce(onNds, CreateRubricCommand.SelectGradeScale(grundschule.id), scale = nds)

        assertEquals(
            WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsRestored),
            back.effect,
        )
    }

    /** Execution was edited on Niedersachsen, so its text there comes back and hides the new one. The others are copied. */
    @Test
    fun reduce_oneCriterionIsBackAndOthersAreCopied_announcesThatTheTextsAreBack() {
        fun CreateRubricSession.pick(scale: GradeScale, from: GradeScale) =
            reduce(this, CreateRubricCommand.SelectGradeScale(scale.id), scale = from)
        fun CreateRubricSession.write(levelKey: String, text: String) =
            reduce(this, CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", levelKey, text))).session

        val onNds = writtenSession(WizardStep.Basics).pick(nds, from = grundschule).session.write("nds-1", "edited")
        val onGrundschule = onNds.pick(grundschule, from = nds).session.write(gradeKey(2), "new")
        val again = onGrundschule.pick(nds, from = grundschule)

        assertEquals(WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsRestored), again.effect)
        val execution = again.session.draft.toRubricForSave(nds, isDraft = true).descriptors.filter { it.criterionId == "exec" }
        assertEquals(listOf("edited", "exec 2"), execution.take(2).map { it.text })
    }

    @Test
    fun reduce_presetWithFewerLevels_announcesJoinedAndThenBack() {
        val four = updateLevels(writtenSession(WizardStep.Levels, missing = leavesWithoutExec), presetOf(LevelPreset.FOUR)).session

        val three = updateLevels(four, presetOf(LevelPreset.THREE))
        assertEquals(WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsJoined(1)), three.effect)

        val back = updateLevels(three.session, presetOf(LevelPreset.FOUR))
        assertEquals(WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsRestored), back.effect)
        assertEquals(four.draft, back.session.draft)
    }

    @Test
    fun reduce_addRenameAndRemoveALevel_announcesNothing() {
        val presetFour = presetOf(LevelPreset.FOUR)
        val session = updateLevels(writtenSession(WizardStep.Levels), presetFour).session
        val levels = checkNotNull(presetFour.customLevels)
        listOf(
            levels.addingAt(1, levels[0].copy(id = "new", startPercent = 0.8)),
            levels.replacingAt(0, levels[0].copy(name = "Top")),
            levels.removingAt(1),
        ).forEach { changed -> assertNull(updateLevels(session, presetFour.copy(customLevels = changed)).effect) }
    }

    /** The saved wizard was too long to keep its scale, and that scale is gone. */
    @Test
    fun reduce_oldScaleUnknown_announcesThatTheTextsWereGathered() {
        val session = writtenSession(WizardStep.Basics)

        val picked = reduce(session, CreateRubricCommand.SelectGradeScale(nds.id), scale = null)

        assertEquals(WizardEffect.AnnounceDescriptors(ScaleChangeOutcome.DescriptorsGathered("1")), picked.effect)
    }

    @Test
    fun reduceScales_deletedOwnScaleLeadsToBasicsAndKeepsTheDraftAndTheCopy() {
        val session = writtenSession(WizardStep.Review).copy(fixedScale = grundschule)
        val source = GradeScaleSource(persistentListOf(kmk, nds), lastSelectedId = nds.id)
        assertEquals(session.copy(step = WizardStep.Basics), reduceScales(session, source))
    }

    @Test
    fun reduceScales_refreshesTheCopyAndFixesOnlyWhatHasInput() {
        val changed = grundschule.copy(totalPoints = 50.0)
        val source = GradeScaleSource(persistentListOf(kmk, changed), lastSelectedId = kmk.id)
        val session = writtenSession(WizardStep.Review).copy(fixedScale = grundschule)
        assertEquals(session.copy(fixedScale = changed), reduceScales(session, source))

        assertEquals(CreateRubricSession.Initial, reduceScales(CreateRubricSession.Initial, source))
        val named = CreateRubricSession.Initial.let { it.copy(draft = it.draft.withBasics("Essay", "")) }
        assertEquals(named.copy(fixedScale = kmk), reduceScales(named, source))
        val noScales = GradeScaleSource(persistentListOf(), lastSelectedId = null)
        assertEquals(named, reduceScales(named, noScales))
    }

    /** With the 8th grade custom levels are the default, but without a descriptor there is nothing to move. */
    @Test
    fun reduceScales_eighthGradeWithoutDescriptors_changesOnlyTheCopy() {
        fun scaleWith(gradeCount: Int) = kmk.copy(grades = kmk.grades.take(gradeCount).toPersistentList())
        val eight = GradeScaleSource(persistentListOf(scaleWith(8)), lastSelectedId = null)
        val nameCleared = CreateRubricSession.Initial.copy(fixedScale = scaleWith(7))
        val named = nameCleared.copy(draft = nameCleared.draft.withBasics("Essay", "").withCriteria(oralExam))

        listOf(nameCleared, named).forEach { session ->
            assertEquals(session.copy(fixedScale = scaleWith(8)), reduceScales(session, eight))
        }
        assertTrue(reduceScales(nameCleared, eight).isPristine)
    }

    @Test
    fun reduce_updateLevelsWithoutScaleIsIgnored() {
        val session = CreateRubricSession.Initial
        assertEquals(ReduceResult(session), reduce(session, CreateRubricCommand.UpdateLevels(invalidLevels), scale = null))
    }

    @Test
    fun reduce_selectGradeScaleKnownAndUnknown() {
        val session = at(WizardStep.Basics)
        assertEquals(ReduceResult(session), reduce(session, CreateRubricCommand.SelectGradeScale("unknown")))
        val switched = reduce(session, CreateRubricCommand.SelectGradeScale(kmk.id)).session
        assertEquals(kmk.id, switched.draft.rubric.gradeScaleId)
    }

    @Test
    fun reduce_draftEditsAreStoredAndBlankNameNeverBlocks() {
        var session = CreateRubricSession.Initial
        session = reduce(session, CreateRubricCommand.SetSubject("Spanish")).session
        session = reduce(session, CreateRubricCommand.SetName("")).session
        session = reduce(session, CreateRubricCommand.UpdateCriteria(oralExam)).session
        session = reduce(session, CreateRubricCommand.EditDescriptor(DescriptorEdit("exec", gradeKey(1), "Fluent"))).session
        assertEquals("Spanish", session.draft.rubric.subject)
        assertEquals("", session.draft.rubric.name)
        assertEquals(oralExam, session.draft.rubric.criteria)
        assertEquals("Fluent", session.draft.rubric.descriptors.single().text)
        session = reduce(session, CreateRubricCommand.SetName("Oral")).session
        assertEquals("Spanish", session.draft.rubric.subject)
        assertEquals(
            WizardStep.Criteria,
            reduce(session.copy(draft = session.draft.withBasics("", "")), CreateRubricCommand.Next).session.step,
        )
    }
}
