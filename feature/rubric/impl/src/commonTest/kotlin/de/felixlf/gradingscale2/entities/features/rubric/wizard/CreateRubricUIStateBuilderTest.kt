package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.invalidLevels
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.writtenSession
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateRubricUIStateBuilderTest {
    @Test
    fun build_nullScalesIsLoading() {
        val state = CreateRubricUIStateBuilder.build(CreateRubricSession.Initial, scales = null, lastSelectedId = null)
        assertTrue(state.isLoading)
        assertNull(state.gradeScale)
        assertTrue(state.levels.isEmpty())
        assertTrue(state.emptyDescriptorCells.isEmpty())
    }

    @Test
    fun build_noScalesBlocksBasicsAndDraftSaving() {
        val state = CreateRubricUIStateBuilder.build(CreateRubricSession.Initial, scales = persistentListOf(), lastSelectedId = null)
        assertFalse(state.isLoading)
        assertNull(state.gradeScale)
        assertFalse(state.canProceed)
        assertFalse(state.canSaveDraft)
        assertFalse(state.levelsValid)
        assertEquals(listOf(true, false, false, false, false), state.stepStates.map { it.isEnabled })
    }

    @Test
    fun build_seedsLastSelectedScale() {
        val state = CreateRubricUIStateBuilder.build(CreateRubricSession.Initial, scales, lastSelectedId = kmk.id)
        assertEquals(kmk, state.gradeScale)
        assertTrue(state.canProceed)
        assertTrue(state.canSaveDraft)
        assertEquals(scales, state.gradeScales)
    }

    @Test
    fun build_ownScaleDeletedBlocksUntilAnotherOneIsChosen() {
        val picked = writtenSession(step = WizardStep.Basics)
        val proposed = CreateRubricSession.Initial.let { it.copy(draft = it.draft.withBasics("Essay", ""), fixedScale = grundschule) }
        listOf(picked, proposed).forEach { session ->
            assertFalse(CreateRubricUIStateBuilder.build(session, scales, lastSelectedId = kmk.id).isGradeScaleDeleted)
            assertFalse(CreateRubricUIStateBuilder.build(session, scales = null, lastSelectedId = null).isGradeScaleDeleted)
            listOf(persistentListOf(kmk), persistentListOf()).forEach { left ->
                val state = CreateRubricUIStateBuilder.build(session, left, lastSelectedId = kmk.id)
                assertTrue(state.isGradeScaleDeleted)
                assertNull(state.gradeScale)
                assertFalse(state.canProceed)
                assertFalse(state.canSaveDraft)
                assertEquals(listOf(true, false, false, false, false), state.stepStates.map { it.isEnabled })
            }
        }
        val untouched = CreateRubricUIStateBuilder.build(CreateRubricSession.Initial, persistentListOf(), lastSelectedId = kmk.id)
        assertFalse(untouched.isGradeScaleDeleted)
    }

    @Test
    fun build_copiesDraftAndCounts() {
        val session = writtenSession(step = WizardStep.Descriptors, missing = setOf("exec" to 6, "range" to 1))
        val state = CreateRubricUIStateBuilder.build(session, scales, lastSelectedId = kmk.id)
        assertEquals(grundschule, state.gradeScale)
        assertEquals("Oral exam", state.name)
        assertEquals("Spanish", state.subject)
        assertEquals(6, state.levels.size)
        assertEquals(36, state.descriptorTotal)
        assertEquals(34, state.descriptorsWritten)
        assertEquals(2, state.emptyDescriptorCells.size)
        assertEquals(session.draft.rubric.descriptors, state.descriptors)
        assertEquals(session.draft.levels, state.levelsDraft)
        assertFalse(state.isNameMissing)
        assertEquals("Oral exam", state.leaveDialogTitleName)
    }

    @Test
    fun build_stepStatesForEachStep() {
        val state = CreateRubricUIStateBuilder.build(writtenSession(step = WizardStep.Levels), scales, lastSelectedId = null)
        assertEquals(listOf(true, true, false, false, false), state.stepStates.map { it.isDone })
        assertEquals(listOf(false, false, true, false, false), state.stepStates.map { it.isCurrent })
        assertEquals(listOf(true, true, true, true, true), state.stepStates.map { it.isEnabled })
        assertEquals(listOf(1, 2, 3, 4, 5), state.stepStates.map { it.number })
    }

    @Test
    fun build_invalidLevelsBlockLevelsAndLaterSteps() {
        val session = writtenSession(step = WizardStep.Levels).let { it.copy(draft = it.draft.copy(levels = invalidLevels)) }
        val state = CreateRubricUIStateBuilder.build(session, scales, lastSelectedId = null)
        assertFalse(state.levelsValid)
        assertFalse(state.canProceed)
        assertEquals(listOf(true, true, true, false, false), state.stepStates.map { it.isEnabled })
        val onCriteria = CreateRubricUIStateBuilder.build(session.copy(step = WizardStep.Criteria), scales, lastSelectedId = null)
        assertTrue(onCriteria.canProceed)
    }

    @Test
    fun build_reviewSavingAndBlankName() {
        val session = writtenSession(step = WizardStep.Review).let { it.copy(draft = it.draft.withBasics("  ", ""), isSaving = true) }
        val state = CreateRubricUIStateBuilder.build(session, scales, lastSelectedId = null)
        assertTrue(state.isNameMissing)
        assertNull(state.leaveDialogTitleName)
        assertFalse(state.canProceed)
        assertFalse(state.canSaveDraft)
        assertTrue(state.isSaving)
    }

    @Test
    fun build_isGradeModeOnlyForOnePerGradeLevels() {
        assertTrue(CreateRubricUIStateBuilder.build(writtenSession(), scales, lastSelectedId = null).isGradeMode)
        val custom = writtenSession().let {
            it.copy(
                draft = it.draft.withLevels(
                    LevelsDraft(LevelModeChoice.Custom, LevelsTestFixtures.levels(85, 60, 40, 0)),
                    grundschule,
                ).draft,
            )
        }
        assertFalse(CreateRubricUIStateBuilder.build(custom, scales, lastSelectedId = null).isGradeMode)
        assertFalse(CreateRubricUIStateBuilder.build(CreateRubricSession.Initial, scales = null, lastSelectedId = null).isGradeMode)
    }
}
