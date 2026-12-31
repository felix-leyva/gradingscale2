package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.context
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.session
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubricOnKmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withNewGradeIds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EditRubricSessionReducerTest {
    private val reducer = EditRubricSessionReducer

    @Test
    fun reducer_editsEmitSaveOnly() {
        val start = session()
        val named = reducer.reduce(start, EditRubricCommand.SetName("Renamed"), context())
        assertEquals("Renamed", named.session.draft.rubric.name)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), named.effects)

        val criteria = reducer.reduce(start, EditRubricCommand.UpdateCriteria(withoutGrammar), context())
        assertEquals(withoutGrammar, criteria.session.draft.rubric.criteria)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), criteria.effects)

        val edit = DescriptorEdit(criterionId = "exec", levelKey = "${grundschule.id}-1", text = "New text")
        val descriptor = reducer.reduce(start, EditRubricCommand.EditDescriptor(edit), context())
        assertEquals(
            "New text",
            descriptor.session.draft.rubric.descriptors.single {
                it.criterionId == "exec" && it.levelKey == edit.levelKey
            }.text,
        )
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), descriptor.effects)
    }

    @Test
    fun reducer_selectGradeScale_unlocked_switchesAndAnnounces() {
        val result = reducer.reduce(session(), EditRubricCommand.SelectGradeScale(kmk.id), context())
        assertEquals(kmk.id, result.session.draft.rubric.gradeScaleId)
        assertEquals(
            persistentListOf(
                EditorEffect.Save,
                EditorEffect.AnnounceScaleChange(kmk.gradeScaleName, grundschule.id, ScaleChangeOutcome.DescriptorsCopied),
            ),
            result.effects,
        )
        assertEquals(session().draft.withGradeScale(kmk, grundschule).draft, result.session.draft)
    }

    @Test
    fun reducer_selectGradeScale_ignoredWhenLockedUnknownSameOrUsageUnknown() {
        val start = session()
        listOf(
            reducer.reduce(start, EditRubricCommand.SelectGradeScale(kmk.id), context(usage = inUse)),
            reducer.reduce(start, EditRubricCommand.SelectGradeScale(kmk.id), context(usage = null)),
            reducer.reduce(start, EditRubricCommand.SelectGradeScale("unknown"), context()),
            reducer.reduce(start, EditRubricCommand.SelectGradeScale(grundschule.id), context()),
        ).forEach { result ->
            assertSame(start, result.session)
            assertTrue(result.effects.isEmpty())
        }
    }

    @Test
    fun reducer_selectGradeScale_customLevelsInUse_switchesWithLevelsUnchanged() {
        val custom = session(storedRubric(levelMode = LevelMode.Custom(customLevels)))
        val result = reducer.reduce(custom, EditRubricCommand.SelectGradeScale(kmk.id), context(usage = inUse))
        assertEquals(kmk.id, result.session.draft.rubric.gradeScaleId)
        assertEquals(
            EditorEffect.AnnounceScaleChange(kmk.gradeScaleName, grundschule.id, ScaleChangeOutcome.LevelsUnchanged),
            result.effects[1],
        )
    }

    @Test
    fun reducer_undoScaleChange_revertsWithoutAnnouncing() {
        val switched = reducer.reduce(session(), EditRubricCommand.SelectGradeScale(kmk.id), context()).session
        val undone = reducer.reduce(switched, EditRubricCommand.UndoScaleChange(grundschule.id), context())
        assertEquals(grundschule.id, undone.session.draft.rubric.gradeScaleId)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), undone.effects)

        val unknown = reducer.reduce(switched, EditRubricCommand.UndoScaleChange("gone"), context())
        assertSame(switched, unknown.session)
        assertTrue(unknown.effects.isEmpty())
    }

    @Test
    fun reducer_currentScaleMissing_announcesWithoutPreviousId() {
        val orphan = session(storedRubric(gradeScaleId = "deleted"))
        val result = reducer.reduce(orphan, EditRubricCommand.SelectGradeScale(kmk.id), context())
        assertEquals(kmk.id, result.session.draft.rubric.gradeScaleId)
        val announce = result.effects[1] as EditorEffect.AnnounceScaleChange
        assertEquals(null, announce.previousGradeScaleId)
        assertEquals(ScaleChangeOutcome.DescriptorsGathered(kmk.grades.first().namedGrade), announce.outcome)
    }

    /** 16 grades to 6: ten texts have no grade of their own, in each of the 6 leaves. */
    @Test
    fun reducer_scaleWithFewerGrades_joinsAndUndoBringsBackEveryText() {
        val start = session(storedRubricOnKmk())
        val joined = reducer.reduce(start, EditRubricCommand.SelectGradeScale(grundschule.id), context())
        val announce = joined.effects[1] as EditorEffect.AnnounceScaleChange
        assertEquals(kmk.id, announce.previousGradeScaleId)
        assertEquals(ScaleChangeOutcome.DescriptorsJoined(60), announce.outcome)
        val texts = joined.session.draft.toRubricForSave(grundschule, isDraft = false).descriptors.filter { it.criterionId == "exec" }
        assertEquals("exec 15 (1+)\n\nexec 14 (1)", texts.first().text)

        val undone = reducer.reduce(joined.session, EditRubricCommand.UndoScaleChange(kmk.id), context())
        assertEquals(start.draft, undone.session.draft)
    }

    /** Execution was edited on Grundschule, so its texts there come back. The other five criteria are joined again. */
    @Test
    fun reducer_oneCriterionIsBackAndOthersAreJoined_announcesThatTheTextsAreBack() {
        val edit = DescriptorEdit(criterionId = "exec", levelKey = "grundschule-1", text = "edited")
        val start = session(storedRubricOnKmk())
        val edited = listOf(EditRubricCommand.SelectGradeScale(grundschule.id), EditRubricCommand.EditDescriptor(edit))
            .fold(start) { session, command -> reducer.reduce(session, command, context()).session }
        val back = reducer.reduce(edited, EditRubricCommand.SelectGradeScale(kmk.id), context()).session

        val again = reducer.reduce(back, EditRubricCommand.SelectGradeScale(grundschule.id), context())

        assertEquals(ScaleChangeOutcome.DescriptorsRestored, (again.effects[1] as EditorEffect.AnnounceScaleChange).outcome)
        val firstTexts = again.session.draft.rubric.descriptors
            .filter { it.levelKey == "grundschule-1" }
            .associate { it.criterionId to it.text }
        assertEquals("edited", firstTexts["exec"])
        assertEquals("range 15 (1+)\n\nrange 14 (1)", firstTexts["range"])
    }

    private fun withoutScale(id: String) = scales.filter { it.id != id }.toImmutableList()

    @Test
    fun reduceScales_scaleDeletedWhileOpen_keepsItsLevelsAndSavesOnce() {
        val seen = reducer.reduceScales(session(), scales)
        assertEquals(session().copy(lastScale = grundschule), seen.session)
        assertTrue(seen.effects.isEmpty())

        val deleted = reducer.reduceScales(seen.session, withoutScale(grundschule.id))
        assertEquals(storedRubric().copy(deletedScaleLevels = Levels.copyOf(grundschule)), deleted.session.draft.rubric)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), deleted.effects)

        val again = reducer.reduceScales(deleted.session, withoutScale(grundschule.id))
        assertSame(deleted.session, again.session)
        assertTrue(again.effects.isEmpty())

        val onNds = reducer.reduce(
            deleted.session,
            EditRubricCommand.SelectGradeScale(nds.id),
            context(scales = withoutScale(grundschule.id)),
        )
        assertEquals(session().draft.withGradeScale(nds, grundschule).draft, onNds.session.draft)
        assertEquals(EditorEffect.AnnounceScaleChange(nds.gradeScaleName, null, ScaleChangeOutcome.DescriptorsCopied), onNds.effects[1])
    }

    @Test
    fun reduceScales_usesTheLastLiveState() {
        val changed = grundschule.copy(grades = grundschule.grades.replacingAt(1, grundschule.grades[1].copy(percentage = 0.75)))
        val seen = listOf(scales, scales.map { if (it.id == changed.id) changed else it }.toImmutableList())
            .fold(session()) { session, emitted -> reducer.reduceScales(session, emitted).session }

        val deleted = reducer.reduceScales(seen, withoutScale(grundschule.id))

        assertEquals(Levels.copyOf(changed), deleted.session.draft.rubric.deletedScaleLevels)
    }

    @Test
    fun reduceScales_deletedBeforeItWasSeenOrCustomLevelsOrCopyThere_fillsNothing() {
        val copy = Levels.copyOf(nds)
        listOf(
            session(),
            session().copy(lastScale = nds),
            session(storedRubric(levelMode = LevelMode.Custom(customLevels))).copy(lastScale = grundschule),
            session(storedRubric().copy(deletedScaleLevels = copy)).copy(lastScale = grundschule),
        ).forEach { start ->
            val result = reducer.reduceScales(start, withoutScale(grundschule.id))
            assertSame(start, result.session)
            assertTrue(result.effects.isEmpty())
        }
    }

    /** The scales are emitted later than the change, so the deletion of the new one must not find the old one. */
    @Test
    fun reducer_scaleChangedThenTheNewOneDeleted_keepsTheLevelsOfTheNewOne() {
        val seen = reducer.reduceScales(session(), scales).session
        val onNds = reducer.reduce(seen, EditRubricCommand.SelectGradeScale(nds.id), context()).session

        val deleted = reducer.reduceScales(onNds, withoutScale(nds.id))

        assertEquals(Levels.copyOf(nds), deleted.session.draft.rubric.deletedScaleLevels)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), deleted.effects)
    }

    /** All scales were deleted and the shipped ones came back with their ids: choosing "the same one" is a change. */
    @Test
    fun reducer_recreatedScale_canBeChosenAndIsLiveThen() {
        val recreated = scales.map { it.withNewGradeIds() }.toImmutableList()
        val seen = reducer.reduceScales(session(), scales).session
        val deleted = reducer.reduceScales(seen, recreated)
        assertEquals(Levels.copyOf(grundschule), deleted.session.draft.rubric.deletedScaleLevels)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), deleted.effects)

        val chosen = reducer.reduce(deleted.session, EditRubricCommand.SelectGradeScale(grundschule.id), context(scales = recreated))
        assertEquals(
            EditorEffect.AnnounceScaleChange(grundschule.gradeScaleName, null, ScaleChangeOutcome.DescriptorsCopied),
            chosen.effects[1],
        )
        assertEquals(
            (1..6).map { "new-grundschule-$it" to "exec $it" },
            chosen.session.draft.toRubricForSave(recreated[0], isDraft = false).descriptors
                .filter { it.criterionId == "exec" }
                .map { it.levelKey to it.text },
        )

        val emittedAgain = reducer.reduceScales(chosen.session, recreated)
        assertEquals(chosen.session, emittedAgain.session)
        assertTrue(emittedAgain.effects.isEmpty())
        val sameAgain = reducer.reduce(chosen.session, EditRubricCommand.SelectGradeScale(grundschule.id), context(scales = recreated))
        assertSame(chosen.session, sameAgain.session)
    }

    /** MINOR 2: the second pick remaps from the first pick's target, read from the session, not from a lagging uiState. */
    @Test
    fun reducer_twoConsecutiveScalePicks_secondPreviousIsFirstTarget() {
        val first = reducer.reduce(session(), EditRubricCommand.SelectGradeScale(kmk.id), context())
        val second = reducer.reduce(first.session, EditRubricCommand.SelectGradeScale(nds.id), context())
        val announce = second.effects[1] as EditorEffect.AnnounceScaleChange
        assertEquals(kmk.id, announce.previousGradeScaleId)
        assertEquals(first.session.draft.withGradeScale(nds, kmk).draft, second.session.draft)
    }

    @Test
    fun reducer_busyAndLeave() {
        val duplicate = reducer.reduce(session(), EditRubricCommand.Duplicate("Oral exam (copy)"), context())
        assertTrue(duplicate.session.isBusy)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Duplicate("Oral exam (copy)")), duplicate.effects)

        val restore = reducer.reduce(session(), EditRubricCommand.RestoreScale("Restored scale"), context())
        assertTrue(restore.session.isBusy)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.RestoreScale("Restored scale")), restore.effects)

        val busy = duplicate.session
        listOf(
            EditRubricCommand.SetName("x"),
            EditRubricCommand.UpdateCriteria(withoutGrammar),
            EditRubricCommand.SelectGradeScale(kmk.id),
            EditRubricCommand.Duplicate("again"),
            EditRubricCommand.RestoreScale("again"),
            EditRubricCommand.UseForEvaluation,
            EditRubricCommand.DeleteRubric,
            EditRubricCommand.SaveNow,
            EditRubricCommand.Back,
        ).forEach { command ->
            val result = reducer.reduce(busy, command, context())
            assertSame(busy, result.session)
            assertTrue(result.effects.isEmpty())
        }

        val back = reducer.reduce(session(), EditRubricCommand.Back, context())
        assertTrue(back.session.isBusy)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Leave), back.effects)

        val failedLeave = session().copy(leaveFailed = true)
        val close = reducer.reduce(failedLeave, EditRubricCommand.Back, context())
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Close), close.effects)

        val edited = reducer.reduce(failedLeave, EditRubricCommand.SetName("y"), context())
        assertFalse(edited.session.leaveFailed)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Save), edited.effects)
        assertEquals(
            persistentListOf<EditorEffect>(EditorEffect.Leave),
            reducer.reduce(edited.session, EditRubricCommand.Back, context()).effects,
        )

        val use = reducer.reduce(session(), EditRubricCommand.UseForEvaluation, context())
        assertTrue(use.session.isBusy)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.OpenNewEvaluation), use.effects)
    }

    @Test
    fun reducer_saveNowOnlyWrites() {
        val start = session().copy(leaveFailed = true)
        val result = reducer.reduce(start, EditRubricCommand.SaveNow, context())
        assertSame(start, result.session)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.SaveNow), result.effects)
    }

    @Test
    fun useForEvaluation_publishesOnlyADraft() {
        val draft = session(storedRubric(isDraft = true)).copy(leaveFailed = true)
        val published = reducer.reduce(draft, EditRubricCommand.UseForEvaluation, context())
        assertFalse(published.session.draft.rubric.isDraft)
        assertFalse(published.session.leaveFailed)
        assertTrue(published.session.isBusy)
        assertEquals(persistentListOf(EditorEffect.Save, EditorEffect.OpenNewEvaluation), published.effects)

        val stored = session().copy(leaveFailed = true)
        val used = reducer.reduce(stored, EditRubricCommand.UseForEvaluation, context())
        assertEquals(stored.draft, used.session.draft)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.OpenNewEvaluation), used.effects)
    }

    @Test
    fun reducer_deleteRubric_isBusyFromTheTapOn_andSavesNothingFirst() {
        val start = session(storedRubric(isDraft = true)).copy(leaveFailed = true)

        val deleting = reducer.reduce(start, EditRubricCommand.DeleteRubric, context())

        assertEquals(start.copy(isBusy = true), deleting.session)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.DeleteRubric), deleting.effects)
        val again = reducer.reduce(deleting.session, EditRubricCommand.DeleteRubric, context())
        assertSame(deleting.session, again.session)
        assertTrue(again.effects.isEmpty())
    }

    @Test
    fun reducer_loadIsIgnored() {
        val start = session()
        val result = reducer.reduce(start, EditRubricCommand.Load("other"), context())
        assertSame(start, result.session)
        assertTrue(result.effects.isEmpty())
    }

    @Test
    fun reducer_shown_savesWhatIsUnsaved_andChangesNothing() {
        val start = session()

        val result = reducer.reduce(start, EditRubricCommand.Shown, context())

        assertSame(start, result.session)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.SaveNow), result.effects)
    }

    /** Another device can delete or split the criterion while its texts are open here. */
    @Test
    fun reducer_editDescriptorOfACriterionThatIsGone_changesNothing() {
        val start = session()
        val edit = DescriptorEdit(criterionId = "gone", levelKey = "${grundschule.id}-1", text = "New text")

        val result = reducer.reduce(start, EditRubricCommand.EditDescriptor(edit), context())

        assertEquals(start.draft, result.session.draft)
    }
}
