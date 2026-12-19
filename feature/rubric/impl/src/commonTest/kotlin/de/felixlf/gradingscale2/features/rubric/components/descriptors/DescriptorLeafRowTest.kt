package de.felixlf.gradingscale2.features.rubric.components.descriptors

import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTestFixtures.leafRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DescriptorLeafRowTest {

    @Test
    fun derivedVals_noneWritten() {
        val row = leafRow(listOf("", "", "", ""))

        assertEquals(0, row.writtenCount)
        assertEquals(4, row.levelCount)
        assertFalse(row.isComplete)
        assertEquals(listOf(false, false, false, false), row.levelWritten)
    }

    @Test
    fun derivedVals_partlyWritten_alignedWithTexts() {
        val row = leafRow(listOf("", "Good", "Fair", "Poor"))

        assertEquals(3, row.writtenCount)
        assertFalse(row.isComplete)
        assertEquals(listOf(false, true, true, true), row.levelWritten)
    }

    @Test
    fun derivedVals_allWritten_isComplete() {
        val row = leafRow(listOf("A", "B", "C", "D"))

        assertEquals(4, row.writtenCount)
        assertTrue(row.isComplete)
    }

    @Test
    fun derivedVals_whitespaceIsNotWritten() {
        val row = leafRow(listOf("   ", "B"))

        assertEquals(listOf(false, true), row.levelWritten)
        assertEquals(1, row.writtenCount)
    }

    @Test
    fun derivedVals_zeroLevels_isComplete() {
        val row = leafRow(emptyList())

        assertEquals(0, row.writtenCount)
        assertEquals(0, row.levelCount)
        assertTrue(row.isComplete)
    }

    @Test
    fun isNameMissing_onlyForBlankNames() {
        assertTrue(leafRow(listOf("A"), name = "").isNameMissing)
        assertTrue(leafRow(listOf("A"), name = "  ").isNameMissing)
        assertFalse(leafRow(listOf("A"), name = "Accents").isNameMissing)
    }
}
