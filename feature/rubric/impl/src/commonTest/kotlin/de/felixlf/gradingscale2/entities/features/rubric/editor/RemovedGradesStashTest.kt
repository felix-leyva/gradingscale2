package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grade
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RemovedGradesStashTest {
    private val accents1 = grade("accents", student = "s1")
    private val accents2 = grade("accents", student = "s2")
    private val conjugation = grade("conj", student = "s1")
    private val otherRubric = grade("elsewhere", student = "s1")

    private fun save(removed: List<CriterionGrade>) =
        EditedRubricSave(removed = persistentListOf(*removed.toTypedArray()), notRestored = persistentListOf())

    @Test
    fun stash_restorableForFiltersByLeafId() {
        val stash = RemovedGradesStash().afterSave(persistentListOf(), save(listOf(otherRubric, accents1, conjugation, accents2)))
        assertEquals(setOf(accents1, accents2), stash.restorableFor(setOf("accents", "exec")).toSet())
        assertTrue(stash.restorableFor(emptySet()).isEmpty())
    }

    @Test
    fun stash_afterSaveDropsEveryAttemptedGradeAndAddsRemoved() {
        val stash = RemovedGradesStash().afterSave(persistentListOf(), save(listOf(accents1, accents2, conjugation)))
        // accents1 restored, accents2 refused (notRestored): both leave the stash (OQ-15); the new removal is added.
        val next = stash.afterSave(persistentListOf(accents1, accents2), save(listOf(otherRubric)))
        assertEquals(setOf(conjugation, otherRubric), next.grades.values.toSet())
    }

    @Test
    fun stash_sameKeyRemovedAgain_newGradeWins() {
        val stash = RemovedGradesStash().afterSave(persistentListOf(), save(listOf(accents1)))
        val regraded = accents1.copy(levelKey = "grundschule-5")
        val next = stash.afterSave(persistentListOf(), save(listOf(regraded)))
        assertEquals(listOf(regraded), next.grades.values.toList())
    }

    @Test
    fun stash_removeThenRestore_isEmpty() {
        val stash = RemovedGradesStash().afterSave(persistentListOf(), save(listOf(accents1, accents2)))
        val restored = stash.restorableFor(setOf("accents"))
        assertTrue(stash.afterSave(restored, save(emptyList())).grades.isEmpty())
    }
}
