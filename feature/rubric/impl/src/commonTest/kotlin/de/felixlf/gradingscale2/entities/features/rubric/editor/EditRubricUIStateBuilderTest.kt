package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.RUBRIC_ID
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.count
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.customLevels
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.inUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notInUse
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.notUsed
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.session
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubricOnKmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withNewGradeIds
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditRubricUIStateBuilderTest {
    private fun build(
        rubric: Rubric = storedRubric(),
        usage: RubricUsage? = notInUse,
        impacts: ImmutableMap<String, CriterionGradeCount> = persistentMapOf(),
        isBusy: Boolean = false,
        status: SaveStatus = SaveStatus.Saved,
        gradeScales: ImmutableList<GradeScale> = scales,
        isScaleRestorable: Boolean = false,
    ): EditRubricUIState = EditRubricUIStateBuilder.build(
        load = EditorLoad.Loaded(RUBRIC_ID, session(rubric).copy(isBusy = isBusy)),
        scales = gradeScales,
        usageInputs = UsageInputs(usage, impacts),
        saveStatus = status,
        isScaleRestorable = isScaleRestorable,
    )

    @Test
    fun builder_loadingAndMissing() {
        assertTrue(
            EditRubricUIStateBuilder.build(
                EditorLoad.Loading,
                scales,
                UsageInputs(notInUse, persistentMapOf()),
                SaveStatus.Saved,
            ).isLoading,
        )
        val noScales = EditRubricUIStateBuilder.build(EditorLoad.Loaded(RUBRIC_ID, session()), null, UsageInputs.Unknown, SaveStatus.Saved)
        assertTrue(noScales.isLoading)
        val missing = EditRubricUIStateBuilder.build(EditorLoad.Missing(RUBRIC_ID), scales, UsageInputs.Unknown, SaveStatus.Saved)
        assertTrue(missing.isMissing)
        assertFalse(missing.isLoading)
        assertEquals(RUBRIC_ID, missing.rubricId)
    }

    /** The id alone says it (#350): a duplicate gets a new one, and a scale of the app is no example. */
    @Test
    fun builder_onlyAnExampleIdIsAnExample() {
        val usage = UsageInputs(notInUse, persistentMapOf())
        fun isExample(id: String) =
            EditRubricUIStateBuilder.build(EditorLoad.Loaded(id, session()), scales, usage, SaveStatus.Saved).isExample

        assertFalse(isExample(RUBRIC_ID))
        assertFalse(isExample("my-example-rubric"))
        assertTrue(isExample("example-oral-presentation"))
        assertTrue(isExample("example-0b0e"))
    }

    /** MINOR 1: until usage is known the tree is not shown, so a graded criterion cannot be deleted unconfirmed. */
    @Test
    fun builder_loadedWithScalesButUsageUnknown_staysLoading() {
        val state = EditRubricUIStateBuilder.build(EditorLoad.Loaded(RUBRIC_ID, session()), scales, UsageInputs.Unknown, SaveStatus.Saved)
        assertTrue(state.isLoading)
        assertFalse(state.isMissing)
        assertTrue(state.criteria.isEmpty())
        assertFalse(state.canChangeScale)
    }

    @Test
    fun builder_resolvesScaleByExactId_neverFallsBack() {
        // kmk sits after the first scale (grundschule) in the list: the exact id wins over position.
        val onKmk = build(storedRubricOnKmk())
        assertEquals(kmk, onKmk.gradeScale)
        assertEquals(16, onKmk.levels.size)
        val deleted = build(storedRubric(gradeScaleId = "deleted"))
        assertNull(deleted.gradeScale)
        assertTrue(deleted.levels.isEmpty())
    }

    /** All scales were deleted and the shipped ones came back: same id, but the texts are on grades that are gone. */
    @Test
    fun builder_recreatedScale_isSaidToBeDeleted() {
        val recreated = scales.map { it.withNewGradeIds() }.toImmutableList()

        val state = build(gradeScales = recreated)
        assertNull(state.gradeScale)
        assertTrue(state.isGradeScaleDeleted)
        assertEquals(EvaluationBlocker.NoGradeScale, state.evaluationBlocker)

        val withoutTexts = build(storedRubric().copy(descriptors = persistentListOf()), gradeScales = recreated)
        assertFalse(withoutTexts.isGradeScaleDeleted)
    }

    @Test
    fun builder_lockMatrix() {
        val custom = storedRubric(levelMode = LevelMode.Custom(customLevels))
        assertFalse(build(usage = inUse).canChangeScale)
        assertTrue(build(usage = inUse).isScaleLocked)
        assertFalse(build(custom, usage = inUse).isScaleLocked)
        assertTrue(build(custom, usage = inUse).canChangeScale)
        assertFalse(build(usage = notInUse).isScaleLocked)
        assertTrue(build(usage = notInUse).canChangeScale)
        assertFalse(build(usage = notInUse, isBusy = true).canChangeScale)

        val deletedInUse = build(storedRubric(gradeScaleId = "deleted"), usage = inUse)
        assertTrue(deletedInUse.isScaleLocked)
        val deletedFree = build(storedRubric(gradeScaleId = "deleted"), usage = notInUse)
        assertFalse(deletedFree.isScaleLocked)
        assertTrue(deletedFree.canChangeScale)
        assertTrue(deletedFree.levels.isEmpty())
        val deletedCustom = build(storedRubric(gradeScaleId = "deleted", levelMode = LevelMode.Custom(customLevels)))
        assertEquals(Levels.forCustomLevels(customLevels), deletedCustom.levels)
    }

    @Test
    fun builder_inUseBoundaryNameMissingAndGradeMode() {
        assertFalse(build(usage = RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 3)).isInUse)
        assertTrue(build(usage = RubricUsage(gradedEvaluationCount = 1, gradedStudentCount = 1, totalEvaluationCount = 1)).isInUse)
        assertTrue(build(storedRubric(name = "")).isNameMissing)
        assertTrue(build(storedRubric(name = "  ")).isNameMissing)
        assertFalse(build(storedRubric(name = "Oral")).isNameMissing)
        assertTrue(build().isGradeMode)
        assertFalse(build(storedRubric(levelMode = LevelMode.Custom(customLevels))).isGradeMode)
    }

    private val noLevels = storedRubric(levelMode = LevelMode.Custom(persistentListOf()))

    private fun customRubric(vararg startPercents: Double): Rubric = storedRubric(
        levelMode = LevelMode.Custom(
            startPercents.mapIndexed { index, start -> CustomLevel("level-$index", "Level $index", start) }.toPersistentList(),
        ),
    )

    @Test
    fun canUseForEvaluation_needsValidLevels() {
        assertBlocked(EvaluationBlocker.NoValidLevels, build(noLevels, usage = notUsed))
        assertBlocked(EvaluationBlocker.NoValidLevels, build(customRubric(0.0), usage = notUsed))
        assertBlocked(EvaluationBlocker.NoValidLevels, build(customRubric(1.2, 0.0), usage = notUsed))
        assertBlocked(null, build(customRubric(0.5, 0.0), usage = notUsed))
        assertBlocked(null, build(storedRubric(), usage = notUsed))
    }

    /** One level per grade is always a valid mode, but a scale whose grades were all deleted gives no level. */
    @Test
    fun canUseForEvaluation_scaleWithoutGrades_isBlocked() {
        val emptyScale = persistentListOf(kmk, grundschule.copy(grades = persistentListOf()))

        assertBlocked(EvaluationBlocker.NoValidLevels, build(usage = notUsed, gradeScales = emptyScale))
        assertBlocked(EvaluationBlocker.NoValidLevels, build(usage = notInUse, gradeScales = emptyScale))
    }

    @Test
    fun canUseForEvaluation_needsAScale() {
        assertBlocked(EvaluationBlocker.NoGradeScale, build(storedRubric(gradeScaleId = "deleted"), usage = notUsed))
        assertBlocked(EvaluationBlocker.NoGradeScale, build(noLevels.copy(gradeScaleId = "deleted"), usage = notUsed))
    }

    /** The button creates one more evaluation, so the evaluations that exist, graded or not, do not help. */
    @Test
    fun canUseForEvaluation_withAnEvaluation_followsTheSameRule() {
        assertFalse(notInUse.isInUse)
        assertEquals(1, notInUse.totalEvaluationCount)
        listOf(notInUse, inUse).forEach { usage ->
            assertBlocked(null, build(usage = usage))
            assertBlocked(EvaluationBlocker.NoValidLevels, build(noLevels, usage = usage))
            assertBlocked(EvaluationBlocker.NoGradeScale, build(noLevels.copy(gradeScaleId = "deleted"), usage = usage))
        }
        assertBlocked(EvaluationBlocker.NoGradeScale, build(storedRubric(gradeScaleId = "deleted"), usage = notInUse))
    }

    /** "Choose a grading scale first" would be impossible to follow. */
    @Test
    fun canUseForEvaluation_deletedScaleThatIsLocked_hasItsOwnReason() =
        assertBlocked(EvaluationBlocker.LockedScaleDeleted, build(storedRubric(gradeScaleId = "deleted"), usage = inUse))

    @Test
    fun isGradeScaleDeleted_onlyWhenTheScalesAreKnownAndMissThisOne() {
        assertFalse(build().isGradeScaleDeleted)
        assertFalse(build(storedRubricOnKmk()).isGradeScaleDeleted)
        assertFalse(build(storedRubric(gradeScaleId = "")).isGradeScaleDeleted, "none was ever chosen")
        listOf(notUsed, notInUse, inUse).forEach { usage ->
            assertTrue(build(storedRubric(gradeScaleId = "deleted"), usage = usage).isGradeScaleDeleted)
        }
        val loading = EditorLoad.Loaded(RUBRIC_ID, session(storedRubric(gradeScaleId = "deleted")))
        val scalesUnknown = EditRubricUIStateBuilder.build(loading, null, UsageInputs(notInUse, persistentMapOf()), SaveStatus.Saved)
        assertFalse(scalesUnknown.isGradeScaleDeleted)
    }

    @Test
    fun canRestoreScale_onlyWhenItIsDeletedAndKnown() {
        val orphan = storedRubric(gradeScaleId = "deleted")
        assertTrue(build(orphan, isScaleRestorable = true).canRestoreScale)
        assertTrue(build(orphan, usage = inUse, isScaleRestorable = true).canRestoreScale)
        assertFalse(build(orphan, isScaleRestorable = false).canRestoreScale)
        assertFalse(build(isScaleRestorable = true).canRestoreScale, "the scale is there again before the offer goes")
        assertFalse(build(storedRubric(gradeScaleId = ""), isScaleRestorable = true).canRestoreScale)
    }

    private fun assertBlocked(expected: EvaluationBlocker?, state: EditRubricUIState) {
        assertEquals(expected == null, state.canUseForEvaluation)
        assertEquals(expected, state.evaluationBlocker)
    }

    @Test
    fun builder_copiesSessionAndStatus() {
        val state = build(status = SaveStatus.Failed, isBusy = true)
        assertEquals(SaveStatus.Failed, state.saveStatus)
        assertTrue(state.isBusy)
        assertEquals(grundschule, state.gradeScale)
        assertEquals("Oral exam", state.name)
        assertEquals(storedRubric().criteria, state.criteria)
        assertEquals(storedRubric().descriptors, state.descriptors)
        assertEquals(scales, state.gradeScales)
    }

    @Test
    fun uiState_deleteImpactFor() {
        val impacts = persistentMapOf(
            "vocab" to count(grades = 9),
            "grammar" to count(grades = 0),
            "accents" to count(grades = 34, students = 34, evaluations = 2),
        )
        val state = build(usage = inUse, impacts = impacts)
        assertNull(state.deleteImpactFor("exec"))
        assertNull(state.deleteImpactFor("grammar"))
        assertEquals(count(grades = 34, students = 34, evaluations = 2), state.deleteImpactFor("accents"))
        assertEquals(count(grades = 9), state.deleteImpactFor("vocab"))
    }
}
