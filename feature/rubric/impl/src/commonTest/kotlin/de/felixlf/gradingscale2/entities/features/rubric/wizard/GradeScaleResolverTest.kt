package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradeScaleResolverTest {
    private val scales = persistentListOf(LevelsTestFixtures.sep, grundschule, kmk)

    @Test
    fun resolve_draftIdWinsOverLastSelected() {
        assertEquals(kmk, GradeScaleResolver.resolve(scales, draftScaleId = kmk.id, lastSelectedId = grundschule.id))
    }

    @Test
    fun resolve_unknownDraftIdFallsBackToLastSelected() {
        assertEquals(grundschule, GradeScaleResolver.resolve(scales, draftScaleId = "gone", lastSelectedId = grundschule.id))
        assertEquals(grundschule, GradeScaleResolver.resolve(scales, draftScaleId = "", lastSelectedId = grundschule.id))
    }

    @Test
    fun resolve_bothUnknownFallsBackToFirst() {
        assertEquals(LevelsTestFixtures.sep, GradeScaleResolver.resolve(scales, draftScaleId = "", lastSelectedId = null))
        assertEquals(LevelsTestFixtures.sep, GradeScaleResolver.resolve(scales, draftScaleId = "x", lastSelectedId = "y"))
    }

    @Test
    fun resolve_emptyListIsNull() {
        assertNull(GradeScaleResolver.resolve(persistentListOf(), draftScaleId = kmk.id, lastSelectedId = kmk.id))
    }
}
