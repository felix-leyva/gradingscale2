package de.felixlf.gradingscale2.entities.features.export

/** Why it returns a whole file: extension, MIME type and bytes belong together, and two features save tables. */
interface WorkbookWriter {
    /**
     * An Excel workbook (`.xlsx`) of [table]. [name] has no extension, as exportFileName gives it; it names the file
     * and, within the rules for sheets, the sheet.
     */
    fun write(table: SheetTable, name: String): ExportFile
}
