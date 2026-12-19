package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.descriptor
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.germanLevels
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.modelWithColumns
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.oralExam
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DescriptorEditorModelTest {

    private val model = DescriptorEditorModelBuilder.build(oralExam, germanLevels, persistentListOf())

    @Test
    fun nextLeafId_wrapsAndHandlesUnknown() {
        assertEquals("word-choice", model.nextLeafId("range"))
        assertEquals("accents", model.nextLeafId("word-choice"))
        assertEquals("execution", model.nextLeafId("structure"))
        assertEquals("range", model.nextLeafId("execution"))
        assertNull(model.nextLeafId("unknown"))
        assertNull(model.nextLeafId("grammar"))
    }

    @Test
    fun nextLeafId_singleLeaf_returnsItself_andNoLeaves_returnsNull() {
        val single = DescriptorEditorModelBuilder.build(
            persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
            germanLevels,
            persistentListOf(),
        )
        val empty = DescriptorEditorModelBuilder.build(persistentListOf(), germanLevels, persistentListOf())

        assertEquals("only", single.nextLeafId("only"))
        assertNull(empty.nextLeafId("only"))
    }

    @Test
    fun leafById_findsTargetAfterDistractors() {
        assertEquals("Sentence structure", model.leafById("structure")?.name)
        assertEquals("Execution", model.leafById("execution")?.name)
        assertNull(model.leafById("grammar"))
        assertNull(model.leafById("unknown"))
    }

    @Test
    fun focusRequest_containsCellOnlyForShownLeafAndColumn() {
        assertTrue(model.containsCell(DescriptorCell("structure", "de-5")))
        assertTrue(model.containsCell(DescriptorCell("range", "de-1")))
        assertFalse(model.containsCell(DescriptorCell("grammar", "de-1")))
        assertFalse(model.containsCell(DescriptorCell("unknown", "de-1")))
        assertFalse(model.containsCell(DescriptorCell("range", "stale-key")))
    }

    @Test
    fun totals_countLeavesTimesColumns() {
        val withTexts = DescriptorEditorModelBuilder.build(
            oralExam,
            germanLevels,
            persistentListOf(descriptor("range", "de-1", "A"), descriptor("execution", "de-6", "B"), descriptor("accents", "de-2", " ")),
        )

        assertEquals(36, withTexts.cellTotal)
        assertEquals(2, withTexts.writtenTotal)
        assertEquals(0, model.writtenTotal)
    }

    @Test
    fun scrollsHorizontally_boundaryAt7() {
        assertFalse(modelWithColumns(7).scrollsHorizontally)
        assertTrue(modelWithColumns(8).scrollsHorizontally)
        assertTrue(modelWithColumns(16).scrollsHorizontally)
        assertEquals(6 * 16, modelWithColumns(16).cellTotal)
    }

    @Test
    fun usesCompactBars_boundaryAt8() {
        assertFalse(modelWithColumns(0).usesCompactBars)
        assertFalse(modelWithColumns(8).usesCompactBars)
        assertTrue(modelWithColumns(9).usesCompactBars)
        assertTrue(modelWithColumns(16).usesCompactBars)
    }
}
