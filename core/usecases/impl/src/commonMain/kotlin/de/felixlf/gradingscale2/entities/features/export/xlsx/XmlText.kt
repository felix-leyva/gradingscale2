package de.felixlf.gradingscale2.entities.features.export.xlsx

/** What Excel holds in one cell; it repairs a file with more. */
private const val MAX_CELL_LENGTH = 32_767
private const val REPLACEMENT = '\uFFFD'

/** Turns texts people typed into XML which every reader gives back as it was. */
internal object XmlText {
    /** An underscore which starts "_xHHHH_": spreadsheets read that as the character with this code. */
    private val escapeLookalike = Regex("_(?=x[0-9A-Fa-f]{4}_)")
    private val lineEnd = Regex("\r\n?")

    /** The content of an element, cut to what a cell holds. */
    fun cell(text: String): String = encode(cut(clean(text)))

    fun attribute(text: String): String = encode(clean(text)).replace("\"", "&quot;")

    /** As a parser reads line ends anyway, and without what XML 1.0 cannot say at all. */
    private fun clean(text: String): String {
        val lines = lineEnd.replace(text, "\n")
        return CharArray(lines.length) { if (isAllowed(lines, it)) lines[it] else REPLACEMENT }.concatToString()
    }

    private fun isAllowed(text: String, index: Int): Boolean {
        val character = text[index]
        return when {
            character.isHighSurrogate() -> text.getOrNull(index + 1)?.isLowSurrogate() == true
            character.isLowSurrogate() -> text.getOrNull(index - 1)?.isHighSurrogate() == true
            character < ' ' -> character == '\t' || character == '\n'
            else -> character != '\uFFFE' && character != '\uFFFF'
        }
    }

    private fun cut(text: String): String = text.take(MAX_CELL_LENGTH).dropLastWhile { it.isHighSurrogate() }

    private fun encode(text: String): String = escapeLookalike.replace(text, "_x005F_")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
