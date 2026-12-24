package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.context
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.nds
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.session
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import kotlinx.collections.immutable.persistentListOf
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
        assertEquals(session().draft.withGradeScaleChange(kmk, grundschule).draft, result.session.draft)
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
        assertEquals(ScaleChangeOutcome.NoDescriptors, announce.outcome)
    }

    /** MINOR 2: the second pick remaps from the first pick's target, read from the session, not from a lagging uiState. */
    @Test
    fun reducer_twoConsecutiveScalePicks_secondPreviousIsFirstTarget() {
        val first = reducer.reduce(session(), EditRubricCommand.SelectGradeScale(kmk.id), context())
        val second = reducer.reduce(first.session, EditRubricCommand.SelectGradeScale(nds.id), context())
        val announce = second.effects[1] as EditorEffect.AnnounceScaleChange
        assertEquals(kmk.id, announce.previousGradeScaleId)
        assertEquals(first.session.draft.withGradeScaleChange(nds, kmk).draft, second.session.draft)
    }

    @Test
    fun reducer_busyAndLeave() {
        val duplicate = reducer.reduce(session(), EditRubricCommand.Duplicate("Oral exam (copy)"), context())
        assertTrue(duplicate.session.isBusy)
        assertEquals(persistentListOf<EditorEffect>(EditorEffect.Duplicate("Oral exam (copy)")), duplicate.effects)

        val busy = duplicate.session
        listOf(
            EditRubricCommand.SetName("x"),
            EditRubricCommand.UpdateCriteria(withoutGrammar),
            EditRubricCommand.SelectGradeScale(kmk.id),
            EditRubricCommand.Duplicate("again"),
            EditRubricCommand.UseForEvaluation,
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
    fun reducer_loadIsIgnored() {
        val start = session()
        val result = reducer.reduce(start, EditRubricCommand.Load("other"), context())
        assertSame(start, result.session)
        assertTrue(result.effects.isEmpty())
    }
}
