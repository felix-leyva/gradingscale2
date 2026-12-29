package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter

private const val MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/**
 * One flat sheet in an Office Open XML package, which Excel, LibreOffice and OpenOffice read. Written by hand because no
 * library covers Android, iOS, desktop and web. Why no author, date or theme: the same table gives the same bytes.
 */
internal class XlsxWorkbookWriter : WorkbookWriter {
    override fun write(table: SheetTable, name: String): ExportFile =
        ExportFile(name = "$name.xlsx", mimeType = MIME_TYPE, content = StoredZip.of(partsOf(table, SheetName.of(name))))

    private fun partsOf(table: SheetTable, sheetName: String): List<ZipPart> {
        val rows = SheetCells.of(table)
        val cells = rows.flatten().filterNotNull()
        val styles = cells.map { it.style }.distinct()
        val strings = SharedStrings(cells.mapNotNull { it.sharedText })
        return listOf(
            WorkbookParts.contentTypes,
            WorkbookParts.packageRelations,
            WorkbookParts.workbook(sheetName),
            WorkbookParts.workbookRelations,
            SheetXml.part(rows, styles, strings),
            StylesXml.part(styles),
            strings.part(),
        )
    }
}
