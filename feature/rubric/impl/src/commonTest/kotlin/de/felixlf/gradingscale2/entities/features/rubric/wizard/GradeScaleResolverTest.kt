package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures.kmk
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsTestFixtures
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradeScaleResolverTest {
    private val scales = persistentListOf(LevelsTestFixtures.sep, grundschule, kmk)

    @Test
    fun resolve_ownIdWinsOverLastSelected() {
        assertEquals(kmk, GradeScaleResolver.resolve(scales, ownScaleId = kmk.id, ownScaleCopy = null, lastSelectedId = grundschule.id))
    }

    @Test
    fun resolve_deletedOwnScaleIsNullAndNeverAnotherOne() {
        assertNull(GradeScaleResolver.resolve(scales, ownScaleId = "gone", ownScaleCopy = null, lastSelectedId = grundschule.id))
        assertNull(GradeScaleResolver.resolve(scales, ownScaleId = "gone", ownScaleCopy = null, lastSelectedId = null))
    }

    @Test
    fun resolve_withoutOwnScaleProposesTheLastSelected() {
        assertEquals(
            grundschule,
            GradeScaleResolver.resolve(scales, ownScaleId = null, ownScaleCopy = null, lastSelectedId = grundschule.id),
        )
    }

    @Test
    fun resolve_withoutOwnAndKnownLastSelectedProposesTheFirst() {
        assertEquals(
            LevelsTestFixtures.sep,
            GradeScaleResolver.resolve(scales, ownScaleId = null, ownScaleCopy = null, lastSelectedId = null),
        )
        assertEquals(
            LevelsTestFixtures.sep,
            GradeScaleResolver.resolve(scales, ownScaleId = null, ownScaleCopy = null, lastSelectedId = "y"),
        )
    }

    @Test
    fun resolve_emptyListIsNull() {
        assertNull(GradeScaleResolver.resolve(persistentListOf(), ownScaleId = kmk.id, ownScaleCopy = null, lastSelectedId = kmk.id))
    }

    @Test
    fun resolve_sameIdWithOnlyNewGradesIsAnotherScale() {
        val seededAgain = kmk.copy(grades = kmk.grades.map { it.copy(uuid = "new-${it.uuid}") }.toPersistentList())
        val withSeeded = persistentListOf(grundschule, seededAgain)
        assertNull(GradeScaleResolver.resolve(withSeeded, kmk.id, ownScaleCopy = kmk, lastSelectedId = grundschule.id))
        assertEquals(seededAgain, GradeScaleResolver.resolve(withSeeded, kmk.id, ownScaleCopy = seededAgain, lastSelectedId = null))
        assertEquals(seededAgain, GradeScaleResolver.resolve(withSeeded, kmk.id, ownScaleCopy = null, lastSelectedId = null))
        val emptyCopy = kmk.copy(grades = persistentListOf())
        assertEquals(seededAgain, GradeScaleResolver.resolve(withSeeded, kmk.id, ownScaleCopy = emptyCopy, lastSelectedId = null))
    }

    @Test
    fun resolve_oneKeptGradeIsStillTheOwnScale() {
        val changed = kmk.copy(grades = persistentListOf(kmk.grades[0].copy(uuid = "added"), kmk.grades.last()))
        val resolved = GradeScaleResolver.resolve(persistentListOf(grundschule, changed), kmk.id, ownScaleCopy = kmk, lastSelectedId = null)
        assertEquals(changed, resolved)
    }
}
