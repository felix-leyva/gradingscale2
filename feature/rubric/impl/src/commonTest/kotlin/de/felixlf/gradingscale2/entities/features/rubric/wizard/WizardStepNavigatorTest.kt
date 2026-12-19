package de.felixlf.gradingscale2.entities.features.rubric.wizard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WizardStepNavigatorTest {
    @Test
    fun next_previous_walkTheFiveStepsAndStopAtTheEnds() {
        assertEquals(WizardStep.Criteria, WizardStepNavigator.next(WizardStep.Basics))
        assertEquals(WizardStep.Review, WizardStepNavigator.next(WizardStep.Descriptors))
        assertNull(WizardStepNavigator.next(WizardStep.Review))
        assertEquals(WizardStep.Descriptors, WizardStepNavigator.previous(WizardStep.Review))
        assertEquals(WizardStep.Basics, WizardStepNavigator.previous(WizardStep.Criteria))
        assertNull(WizardStepNavigator.previous(WizardStep.Basics))
    }

    @Test
    fun canEnter_backwardAndSameStepAlwaysAllowed() {
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Basics, WizardStep.Review, hasGradeScale = false, levelsValid = false))
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Levels, WizardStep.Descriptors, hasGradeScale = true, levelsValid = false))
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Basics, WizardStep.Basics, hasGradeScale = false, levelsValid = false))
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Review, WizardStep.Review, hasGradeScale = true, levelsValid = false))
    }

    @Test
    fun canEnter_forwardPastLevelsNeedsValidLevels() {
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Levels, WizardStep.Basics, hasGradeScale = true, levelsValid = false))
        assertFalse(WizardStepNavigator.canEnter(WizardStep.Descriptors, WizardStep.Levels, hasGradeScale = true, levelsValid = false))
        assertFalse(WizardStepNavigator.canEnter(WizardStep.Review, WizardStep.Basics, hasGradeScale = true, levelsValid = false))
        assertTrue(WizardStepNavigator.canEnter(WizardStep.Review, WizardStep.Basics, hasGradeScale = true, levelsValid = true))
    }

    @Test
    fun canEnter_withoutScaleNothingForward() {
        listOf(WizardStep.Criteria, WizardStep.Levels, WizardStep.Descriptors, WizardStep.Review).forEach { target ->
            assertFalse(WizardStepNavigator.canEnter(target, WizardStep.Basics, hasGradeScale = false, levelsValid = true), "$target")
        }
    }
}
