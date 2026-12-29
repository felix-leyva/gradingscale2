package de.felixlf.gradingscale2.entities.features.export.xlsx

private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
private const val DOCUMENT_RELATIONS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml"

/** What says which parts there are and how they belong together. */
internal object WorkbookParts {
    const val NAMESPACE = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"

    val contentTypes = ZipPart.xml(
        "[Content_Types].xml",
        "<Types xmlns=\"$PACKAGE/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            contentTypeOf("/xl/workbook.xml", "sheet.main") +
            contentTypeOf("/xl/worksheets/sheet1.xml", "worksheet") +
            contentTypeOf("/xl/styles.xml", "styles") +
            contentTypeOf("/xl/sharedStrings.xml", "sharedStrings") +
            "</Types>",
    )

    val packageRelations = ZipPart.xml("_rels/.rels", relations("officeDocument" to "xl/workbook.xml"))

    /** The order gives the ids: the sheet is rId1, as [workbook] says. */
    val workbookRelations = ZipPart.xml(
        "xl/_rels/workbook.xml.rels",
        relations("worksheet" to "worksheets/sheet1.xml", "styles" to "styles.xml", "sharedStrings" to "sharedStrings.xml"),
    )

    fun workbook(sheetName: String): ZipPart = ZipPart.xml(
        "xl/workbook.xml",
        "<workbook xmlns=\"$NAMESPACE\" xmlns:r=\"$DOCUMENT_RELATIONS\"><bookViews><workbookView/></bookViews>" +
            "<sheets><sheet name=\"${XmlText.attribute(sheetName)}\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
    )

    private fun contentTypeOf(partName: String, type: String) =
        "<Override PartName=\"$partName\" ContentType=\"$CONTENT_TYPE.$type+xml\"/>"

    /** [targets] are pairs of the kind of a part and its path, so that both cannot drift apart. */
    private fun relations(vararg targets: Pair<String, String>): String = targets.withIndex().joinToString(
        separator = "",
        prefix = "<Relationships xmlns=\"$PACKAGE/relationships\">",
        postfix = "</Relationships>",
    ) { (index, relation) ->
        "<Relationship Id=\"rId${index + 1}\" Type=\"$DOCUMENT_RELATIONS/${relation.first}\" Target=\"${relation.second}\"/>"
    }
}
