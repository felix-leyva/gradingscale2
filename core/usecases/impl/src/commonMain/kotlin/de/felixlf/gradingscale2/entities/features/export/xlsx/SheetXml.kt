package de.felixlf.gradingscale2.entities.features.export.xlsx

private const val MIN_WIDTH = 8
private const val MAX_WIDTH = 60
private const val WIDTH_MARGIN = 2
private const val LETTERS = 26

/** The sheet, with the title row and the first column frozen, so that names stay in sight. */
internal object SheetXml {
    fun part(rows: List<List<SheetCell?>>, styles: List<CellStyle>, strings: SharedStrings): ZipPart {
        val columnCount = rows.first().size
        return ZipPart.xml(
            "xl/worksheets/sheet1.xml",
            "<worksheet xmlns=\"${WorkbookParts.NAMESPACE}\">" +
                "<dimension ref=\"A1:${columnName(columnCount - 1)}${rows.size}\"/>" +
                FROZEN_VIEW + columns(rows, columnCount) +
                "<sheetData>${rows.indices.joinToString("") { row(it, rows[it], styles, strings) }}</sheetData></worksheet>",
        )
    }

    /** "A" for 0, "AA" for 26. */
    fun columnName(index: Int): String {
        val letter = 'A' + index % LETTERS
        return if (index < LETTERS) letter.toString() else columnName(index / LETTERS - 1) + letter
    }

    /** In characters: the longest text of each column and a margin. */
    fun widths(rows: List<List<SheetCell?>>, columnCount: Int): List<Int> = List(columnCount) { column ->
        val longest = rows.maxOfOrNull { it.getOrNull(column)?.shown?.length ?: 0 } ?: 0
        (longest + WIDTH_MARGIN).coerceIn(MIN_WIDTH, MAX_WIDTH)
    }

    private fun columns(rows: List<List<SheetCell?>>, columnCount: Int): String =
        widths(rows, columnCount).withIndex().joinToString(separator = "", prefix = "<cols>", postfix = "</cols>") { (index, width) ->
            "<col min=\"${index + 1}\" max=\"${index + 1}\" width=\"$width\" customWidth=\"1\"/>"
        }

    private fun row(index: Int, cells: List<SheetCell?>, styles: List<CellStyle>, strings: SharedStrings): String {
        val written = cells.withIndex().joinToString("") { (column, cell) ->
            cell?.let { cellXml("${columnName(column)}${index + 1}", it, styles, strings) }.orEmpty()
        }
        return "<row r=\"${index + 1}\">$written</row>"
    }

    private fun cellXml(reference: String, cell: SheetCell, styles: List<CellStyle>, strings: SharedStrings): String {
        val opening = "<c r=\"$reference\" s=\"${StylesXml.indexOf(cell.style, styles)}\""
        val number = cell.number
        return if (number != null) {
            "$opening><v>${number.value}</v></c>"
        } else {
            "$opening t=\"s\"><v>${strings.indexOf(checkNotNull(cell.sharedText))}</v></c>"
        }
    }

    private const val FROZEN_VIEW = "<sheetViews><sheetView workbookViewId=\"0\">" +
        "<pane xSplit=\"1\" ySplit=\"1\" topLeftCell=\"B2\" activePane=\"bottomRight\" state=\"frozen\"/>" +
        "<selection pane=\"topRight\" activeCell=\"B1\" sqref=\"B1\"/>" +
        "<selection pane=\"bottomLeft\" activeCell=\"A2\" sqref=\"A2\"/>" +
        "<selection pane=\"bottomRight\" activeCell=\"B2\" sqref=\"B2\"/>" +
        "</sheetView></sheetViews>"
}
