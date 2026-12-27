package de.felixlf.gradingscale2.entities.features.export

/**
 * Reads CSV as spreadsheets do, also CSV written for another delimiter: a quote opens a quoted part only at the start of a
 * field, and whatever follows the closing quote belongs to the field as it is.
 */
internal object LenientCsvParser {
    private val field = Regex("\"((?:[^\"]|\"\")*)\"?")

    fun parse(csv: String, delimiter: Char): List<List<String>> {
        val lines = mutableListOf<List<String>>()
        var cells = mutableListOf<String>()
        var index = 0
        while (index < csv.length) {
            val quoted = field.matchAt(csv, index)
            val start = quoted?.range?.last?.plus(1) ?: index
            var end = start
            while (end < csv.length && csv[end] != delimiter && csv[end] != '\r' && csv[end] != '\n') end++
            cells += quoted?.groupValues?.get(1)?.replace("\"\"", "\"").orEmpty() + csv.substring(start, end)
            index = end + if (csv.startsWith("\r\n", end)) 2 else 1
            if (end >= csv.length || csv[end] != delimiter) {
                lines += cells
                cells = mutableListOf()
            }
        }
        return lines
    }
}
