package de.felixlf.gradingscale2.entities.features.export

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CsvWriterTest {

    private val bom = "\uFEFF"

    private fun write(vararg texts: String, dialect: CsvDialect = CsvDialect.Comma): String =
        CsvWriter.write(listOf(texts.map(CsvCell::Text)), dialect).removePrefix(bom).removeSuffix("\r\n")

    @Test
    fun the_file_starts_with_the_byte_order_mark_and_every_line_ends_with_crlf() {
        val lines = listOf(listOf(CsvCell.Text("Müller"), CsvCell.Count(3)), listOf(CsvCell.Text("b"), CsvCell.Count(0)))

        val csv = CsvWriter.write(lines, CsvDialect.Comma)

        assertContentEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), csv.encodeToByteArray().copyOf(3))
        assertEquals("${bom}Müller,3\r\nb,0\r\n", csv)
    }

    @Test
    fun each_dialect_joins_with_its_delimiter() {
        assertEquals("Ärger,öfter,ß", write("Ärger", "öfter", "ß"))
        assertEquals("Ärger;öfter;ß", write("Ärger", "öfter", "ß", dialect = CsvDialect.Semicolon))
    }

    @Test
    fun a_field_with_a_delimiter_of_either_dialect_or_a_break_is_quoted_in_both() {
        CsvDialect.entries.forEach { dialect ->
            listOf("a,b", "a;b", "a\tb", "a\rb", "a\nb", " a", "a ", "\u00A0a").forEach { text ->
                assertEquals("\"$text\"", write(text, dialect = dialect), "$dialect <$text>")
            }
            assertEquals("\"a \"\"b\"\" c\"", write("a \"b\" c", dialect = dialect))
            assertEquals("Anna Maria O'Brien", write("Anna Maria O'Brien", dialect = dialect))
        }
    }

    @Test
    fun texts_are_guarded_against_the_spreadsheet_and_numbers_are_not() {
        assertEquals("'=1+1,'1-2,\"'-a,b\"", write("=1+1", "1-2", "-a,b"))
    }

    @Test
    fun a_text_of_digits_is_guarded_only_where_the_dialect_would_convert_it() {
        assertEquals("'1.3;\"1,3\";'1.000", write("1.3", "1,3", "1.000", dialect = CsvDialect.Semicolon))
        assertEquals("1.3,\"'1,3\",\"'1,000\"", write("1.3", "1,3", "1,000", dialect = CsvDialect.Comma))
    }

    @Test
    fun a_percent_is_the_graded_value_cut_to_two_decimals_with_the_separator_of_the_dialect() {
        fun percent(fraction: Double, dialect: CsvDialect) =
            CsvWriter.write(listOf(listOf(CsvCell.Percent(fraction))), dialect).removePrefix(bom).removeSuffix("\r\n")

        assertEquals("81", percent(8.1 / 10, CsvDialect.Comma))
        assertEquals("80.99", percent(0.80999, CsvDialect.Comma))
        assertEquals("\"80,99\"", percent(0.80999, CsvDialect.Semicolon))
        assertEquals("81", percent(0.25 * 0.27 + 0.75 * 0.99, CsvDialect.Semicolon))
        assertEquals("100", percent(1.0, CsvDialect.Semicolon))
    }

    @Test
    fun opened_with_its_own_delimiter_a_file_gives_back_the_texts() {
        val texts = listOf("a,b", "x;y", "\"q\"", "two\r\nlines", " spaced ", "Jürgen")

        CsvDialect.entries.forEach { dialect ->
            val csv = CsvWriter.write(listOf(texts.map(CsvCell::Text), texts.map(CsvCell::Text)), dialect).removePrefix(bom)

            assertEquals(listOf(texts, texts), LenientCsvParser.parse(csv, dialect.delimiter), "$dialect")
        }
    }

    @Test
    fun opened_with_the_other_delimiter_no_cell_becomes_a_formula() {
        val triggers = listOf("=", "+", "-", "@", "＝", "＋", "－", "＠")
        val prefixes = listOf(
            "", "x,", "x;", "x\t", "x\r\n", "x, ", "x,\"", "x;\"\"", "x\",", "x\";", ",", ";", "\"",
            "x,\r\n", "x;,", "x, \" ; ",
        )
        val suffixes = listOf("", "1", ",", ";", "\"", ",\"", ";\"", "\",y", "\";y")
        val texts = triggers.flatMap { trigger -> prefixes.flatMap { prefix -> suffixes.map { "$prefix${trigger}cmd$it" } } }
        val others = mapOf(CsvDialect.Semicolon to ',', CsvDialect.Comma to ';')

        others.forEach { (dialect, other) ->
            val lines = texts.chunked(3).map { chunk -> chunk.map(CsvCell::Text) + CsvCell.Percent(0.805) }
            val csv = CsvWriter.write(lines, dialect).removePrefix(bom)

            listOf(other, '\t').forEach { delimiter ->
                LenientCsvParser.parse(csv, delimiter).flatten().forEach { cell ->
                    val start = cell.trimStart().firstOrNull()?.toString()
                    assertTrue(start !in triggers, "$dialect read with '$delimiter' gives <$cell>")
                }
            }
        }
    }
}
