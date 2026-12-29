package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.TableCell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CellNumberTest {
    private fun grade(text: String) = CellNumber.of(TableCell.Grade(text))

    @Test
    fun a_grade_which_is_no_plain_number_stays_text() {
        listOf(
            "2+", "3-", "-1", "+1", "05", "007", "00", "1.", ".5", "1,", "1.234", "1,000", "12.10.2026", "1e5", "1 ", " 1", "1/2", "50%",
            "A", "", "１", "٢", "1234567890", "1,2,3",
        ).forEach { assertNull(grade(it), it) }
    }

    @Test
    fun a_plain_grade_is_a_number() {
        assertEquals(CellNumber("2", null), grade("2"))
        assertEquals(CellNumber("0", null), grade("0"))
        assertEquals(CellNumber("15", null), grade("15"))
        assertEquals(CellNumber("123456789", null), grade("123456789"))
        assertEquals(CellNumber("1.3", null), grade("1,3"))
        assertEquals(CellNumber("1.35", null), grade("1.35"))
        assertEquals(CellNumber("0.5", null), grade("0,5"))
        assertEquals(CellNumber("1.05", null), grade("1,05"))
    }

    @Test
    fun a_trailing_zero_stays_in_sight() {
        assertEquals(CellNumber("1.0", "0.0"), grade("1,0"))
        assertEquals(CellNumber("10.50", "0.00"), grade("10.50"))
        assertEquals(CellNumber("2.00", "0.00"), grade("2,00"))
        assertEquals(CellNumber("10", null), grade("10"))
    }

    @Test
    fun a_name_or_title_is_never_a_number() {
        assertNull(CellNumber.of(TableCell.Text("2")))
    }

    @Test
    fun a_percentage_of_an_evaluation_stays_as_it_is() {
        assertEquals(CellNumber("87.7", null), CellNumber.of(TableCell.Number("87.7")))
        assertEquals(CellNumber("100", null), CellNumber.of(TableCell.Number("100")))
    }

    @Test
    fun a_threshold_in_points_shows_as_many_decimals_as_it_has() {
        fun points(value: String) = CellNumber.of(TableCell.Number(value, isMinimum = true))

        assertEquals(CellNumber("9", "\"≥ \"0"), points("9"))
        assertEquals(CellNumber("32.5", "\"≥ \"0.0"), points("32.5"))
        assertEquals(CellNumber("6.25", "\"≥ \"0.00"), points("6.25"))
    }

    @Test
    fun a_percent_cell_holds_the_fraction() {
        fun fraction(percent: String) = CellNumber.of(TableCell.Number(percent, isPercent = true))?.value

        mapOf(
            "81.5" to "0.815",
            "100" to "1",
            "0.07" to "0.0007",
            "0" to "0",
            "5" to "0.05",
            "50" to "0.5",
            "92.25" to "0.9225",
            "150" to "1.5",
            "1000" to "10",
            "-5" to "-0.05",
        ).forEach { (percent, expected) -> assertEquals(expected, fraction(percent), percent) }
    }

    @Test
    fun a_percent_threshold_has_the_sign_in_its_format() {
        val cell = TableCell.Number("81.5", isMinimum = true, isPercent = true)

        assertEquals(CellNumber("0.815", "\"≥ \"0.0%"), CellNumber.of(cell))
        assertEquals(CellNumber("0.3", "0%"), CellNumber.of(TableCell.Number("30", isPercent = true)))
    }
}
