package de.felixlf.gradingscale2.entities.features.export.xlsx

/** Numbers of own number formats start here; lower ones are built into spreadsheets. */
private const val FIRST_FORMAT_ID = 164

/**
 * The formats of the sheet. Index 0 is the plain style of every cell which is not written, without alignment, so that
 * what a teacher types into one behaves as usual.
 */
internal object StylesXml {
    fun indexOf(style: CellStyle, styles: List<CellStyle>): Int = styles.indexOf(style) + 1

    fun part(styles: List<CellStyle>): ZipPart {
        val formats = styles.mapNotNull { it.numberFormat }.distinct()
        return ZipPart.xml(
            "xl/styles.xml",
            "<styleSheet xmlns=\"${WorkbookParts.NAMESPACE}\">" + numberFormats(formats) + FONTS_FILLS_BORDERS +
                "<cellXfs count=\"${styles.size + 1}\">" + PLAIN_XF + styles.joinToString("") { xf(it, formats) } + "</cellXfs>" +
                "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>",
        )
    }

    private fun numberFormats(formats: List<String>): String {
        if (formats.isEmpty()) return ""
        return formats.withIndex().joinToString(
            separator = "",
            prefix = "<numFmts count=\"${formats.size}\">",
            postfix = "</numFmts>",
        ) { (index, format) -> "<numFmt numFmtId=\"${FIRST_FORMAT_ID + index}\" formatCode=\"${XmlText.attribute(format)}\"/>" }
    }

    /** The apply flags: without them a reader may take format, font and alignment from the cell style "Normal". */
    private fun xf(style: CellStyle, formats: List<String>): String {
        val format = style.numberFormat?.let { FIRST_FORMAT_ID + formats.indexOf(it) } ?: 0
        val font = if (style.isBold) 1 else 0
        val side = if (style.isCentred) "center" else "left"
        return "<xf numFmtId=\"$format\" fontId=\"$font\" fillId=\"0\" borderId=\"0\" xfId=\"0\" " +
            "applyNumberFormat=\"1\" applyFont=\"1\" applyAlignment=\"1\"><alignment horizontal=\"$side\"/></xf>"
    }

    private const val PLAIN_XF = "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"

    private const val PLAIN_STYLE_XF = "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/>"

    private const val FONT = "<sz val=\"11\"/><name val=\"Calibri\"/><family val=\"2\"/>"

    /** The two fills must be these: spreadsheets expect them. */
    private const val FONTS_FILLS_BORDERS = "<fonts count=\"2\"><font>$FONT</font><font><b/>$FONT</font></fonts>" +
        "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\">$PLAIN_STYLE_XF</cellStyleXfs>"
}
