package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.TableCell
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CellStyleTest {
    private val combinations = listOf(null, "0", "0.0", "\"≥ \"0.0%").flatMap { format ->
        listOf(true, false).flatMap { isCentred -> listOf(true, false).map { CellStyle(format, isCentred, isBold = it) } }
    }

    @Test
    fun each_combination_has_its_own_index_after_the_plain_one() {
        assertEquals((1..16).toList(), combinations.map { StylesXml.indexOf(it, combinations) })
    }

    @Test
    fun the_title_row_is_bold_and_all_but_the_first_column_are_centred() {
        val table = SheetTable(
            header = persistentListOf<TableCell>(TableCell.Text("Name"), TableCell.Text("Grade")),
            rows = persistentListOf(
                listOf(TableCell.Text("Ana"), TableCell.Grade("1,0")).toImmutableList(),
                listOf(TableCell.Text("Ben"), TableCell.Text("")).toImmutableList(),
            ),
        )

        val (header, ana, ben) = SheetCells.of(table)

        assertEquals(
            listOf(CellStyle(null, isCentred = false, isBold = true), CellStyle(null, isCentred = true, isBold = true)),
            header.map { it?.style },
        )
        assertEquals(
            listOf(CellStyle(null, isCentred = false, isBold = false), CellStyle("0.0", isCentred = true, isBold = false)),
            ana.map { it?.style },
        )
        assertNull(ben[1])
    }
}
