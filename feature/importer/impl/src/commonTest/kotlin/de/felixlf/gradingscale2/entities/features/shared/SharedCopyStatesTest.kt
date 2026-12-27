package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

class SharedCopyStatesTest {
    private val id = SharedTestData.id(1)
    private val scale = scale("shared", "Points")
    private val content = SharedContent.Scale(scale)

    private fun scale(scaleId: String, name: String) = GradeScale(
        id = scaleId,
        gradeScaleName = name,
        totalPoints = 10.0,
        grades = persistentListOf(Grade("A", 0.5, scaleId, name, "$scaleId-a")),
    )

    private fun state(vararg scales: GradeScale, imported: List<ImportedItem> = emptyList()) =
        SharedCopyStates.of(id, content, OwnItems(imported.toImmutableList(), scales.toList().toImmutableList()), progress = null)

    private fun importedScale(itemId: String, shareId: String = id.value) =
        ImportedItem(SharedType.GradeScales, itemId, shareId, "DE", null, 5)

    @Test
    fun aScaleWithTheSameNameAndGrades_countsAsOwned_withoutADate() {
        assertEquals(OwnCopy("mine", importedAt = null), state(scale("other", "Other"), scale("mine", "Points")).own)
        assertNull(state(scale("other", "Other")).own)
    }

    @Test
    fun theImportedScale_goesBeforeAnIdenticalOne() {
        val own = state(scale("mine", "Points"), scale("copy", "Renamed"), imported = listOf(importedScale("copy"))).own

        assertEquals(OwnCopy("copy", importedAt = 5), own)
    }

    @Test
    fun aRubricShare_saysWhetherItsScaleIsThere() {
        val rubric = checkNotNull(SharedTestData.rubricItem(1).content as? SharedContent.RubricWithScale)
        fun reuses(vararg scales: GradeScale) =
            SharedCopyStates.of(id, rubric, OwnItems(persistentListOf(), scales.toList().toImmutableList()), null).reusesScale

        assertTrue(reuses(rubric.scale.copy(id = "mine")))
        assertFalse(reuses(scale("other", "Other")))
    }

    @Test
    fun progressOfAnotherItem_isNotShown() {
        val own = OwnItems(persistentListOf(), persistentListOf())

        val running = SharedCopyStates.of(id, content, own, ImportProgress.Running(SharedTestData.id(2)))
        val failed = SharedCopyStates.of(id, content, own, ImportProgress.Failed(SharedTestData.id(2), ImportSharedError.NotSaved))

        assertFalse(running.isImporting)
        assertFalse(running.canImport, "one import at a time")
        assertNull(failed.error)
        assertTrue(failed.canImport)
    }
}
