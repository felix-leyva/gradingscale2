package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.grundschule
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.kmk
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.scales
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.storedRubric
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorTestFixtures.withoutGrammar
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorSaveMappingTest {
    private val stored = storedRubric(isDraft = true).copy(deletedScaleLevels = Levels.copyOf(grundschule))
    private val draft = RubricDraft.fromRubric(stored).withCriteria(withoutGrammar)
    private val gradedTexts = stored.descriptors.filterNot { it.criterionId in listOf("accents", "conj", "structure") }

    /** Deleted, and not read yet. */
    private val withoutTheScale = listOf(persistentListOf(kmk), null)

    @Test
    fun withoutTheScale_onlyTextsOfCriteriaThatAreNotGraded_areLeftOut() = withoutTheScale.forEach { known ->
        val saved = EditorSaveMapping.rubricForSave(draft, known)

        assertEquals(gradedTexts, saved.descriptors.toList())
        assertEquals(draft.rubric, saved.copy(descriptors = draft.rubric.descriptors))
        assertEquals(stored.deletedScaleLevels, saved.deletedScaleLevels)
    }

    /** Nothing tells which levels the rubric has, so no text is dropped for its level. */
    @Test
    fun withoutTheScale_textsOfEveryLevelStay() = withoutTheScale.forEach { known ->
        val other = Descriptor(rubricId = stored.id, criterionId = "exec", levelKey = "another level", text = "kept")
        val withOther = RubricDraft.fromRubric(stored.copy(descriptors = stored.descriptors.adding(other)))

        assertEquals(withOther.rubric, EditorSaveMapping.rubricForSave(withOther, known))
    }

    @Test
    fun withTheScale_theSameTextsAreLeftOut_andTheCopyOfItsLevels() {
        val saved = EditorSaveMapping.rubricForSave(draft, scales)

        assertEquals(gradedTexts, saved.descriptors.toList())
        assertEquals(persistentListOf(), saved.deletedScaleLevels)
        assertEquals(true, saved.isDraft)
    }
}
