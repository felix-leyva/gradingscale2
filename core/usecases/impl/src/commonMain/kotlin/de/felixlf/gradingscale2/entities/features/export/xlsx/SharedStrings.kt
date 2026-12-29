package de.felixlf.gradingscale2.entities.features.export.xlsx

/** Each text of the sheet once, as spreadsheets write it themselves. [texts] are already XML text, one for each use. */
internal class SharedStrings(private val texts: List<String>) {
    private val indexes: Map<String, Int> = texts.distinct().withIndex().associate { (index, text) -> text to index }

    fun indexOf(text: String): Int = indexes.getValue(text)

    fun part(): ZipPart = ZipPart.xml(
        "xl/sharedStrings.xml",
        indexes.keys.joinToString(
            separator = "",
            prefix = "<sst xmlns=\"${WorkbookParts.NAMESPACE}\" count=\"${texts.size}\" uniqueCount=\"${indexes.size}\">",
            postfix = "</sst>",
        ) { "<si><t xml:space=\"preserve\">$it</t></si>" },
    )
}
