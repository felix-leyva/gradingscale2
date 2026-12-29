package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Here, as :core:usecases:api has no tests of its own. */
class TableCellTest {
    @Test
    fun a_number_takes_only_a_plain_decimal() {
        val others = listOf("", " 1", "1 ", "1,5", "1.", ".5", "05", "-", "--1", "+1", "1e5", "1.5E-3") +
            listOf("NaN", "Infinity", "≥ 1", "50%", "1.000.000", "１")

        others.forEach { value -> assertFailsWith<IllegalArgumentException>(value) { TableCell.Number(value) } }
        listOf("0", "7", "-1", "0.5", "32.50", "1000000").forEach { TableCell.Number(it) }
    }

    @Test
    fun a_number_shows_its_minimum_and_percent_signs() {
        assertEquals("87.7", TableCell.Number("87.7").text)
        assertEquals("≥ 32.5", TableCell.Number("32.5", isMinimum = true).text)
        assertEquals("81.5%", TableCell.Number("81.5", isPercent = true).text)
        assertEquals("≥ 81.5%", TableCell.Number("81.5", isMinimum = true, isPercent = true).text)
    }
}
