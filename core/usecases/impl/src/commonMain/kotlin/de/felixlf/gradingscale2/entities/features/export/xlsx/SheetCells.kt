package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.TableCell

/** The rows of a sheet, header first. A null cell is left out of the sheet: it has nothing to show. */
internal object SheetCells {
    fun of(table: SheetTable): List<List<SheetCell?>> = (listOf(table.header) + table.rows).mapIndexed { row, cells ->
        cells.mapIndexed { column, cell -> cellOf(cell, isHeader = row == 0, isFirstColumn = column == 0) }
    }

    private fun cellOf(cell: TableCell, isHeader: Boolean, isFirstColumn: Boolean): SheetCell? {
        if (cell.text.isEmpty()) return null
        val number = CellNumber.of(cell)
        val style = CellStyle(numberFormat = number?.format, isCentred = !isFirstColumn, isBold = isHeader)
        return SheetCell(shown = cell.text, number = number, style = style)
    }
}
