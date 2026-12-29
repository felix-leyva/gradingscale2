package de.felixlf.gradingscale2.entities.features.export.xlsx

import kotlin.test.Test
import kotlin.test.assertEquals

class SheetXmlTest {
    private fun cell(shown: String) = SheetCell(shown, number = null, style = CellStyle(null, isCentred = true, isBold = false))

    @Test
    fun columns_are_named_as_spreadsheets_count_them() {
        mapOf(0 to "A", 1 to "B", 25 to "Z", 26 to "AA", 27 to "AB", 51 to "AZ", 52 to "BA", 701 to "ZZ", 702 to "AAA")
            .forEach { (index, name) -> assertEquals(name, SheetXml.columnName(index), "$index") }
    }

    @Test
    fun a_column_is_as_wide_as_its_longest_text_within_limits() {
        val rows = listOf(
            listOf(cell("ab"), cell("a".repeat(6)), cell("a".repeat(20)), cell("a".repeat(58)), cell("a".repeat(59)), null),
            listOf(cell("a"), cell("a".repeat(7)), cell("a".repeat(3)), null, cell("a"), null),
        )

        assertEquals(listOf(8, 9, 22, 60, 60, 8), SheetXml.widths(rows, columnCount = 6))
    }
}
