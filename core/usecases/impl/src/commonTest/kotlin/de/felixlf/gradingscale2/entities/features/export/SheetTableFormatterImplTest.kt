package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SheetTableFormatterImplTest {
    private val sut = SheetTableFormatterImpl()

    private fun text(value: String) = TableCell.Text(value)

    private fun formatted(value: String) = TableCell.Formatted(value)

    /** The texts of the cells, row by row, header first. */
    private fun htmlCells(table: SheetTable, dialect: CsvDialect): List<List<String>> = sut.html(table, dialect)
        .split("<tr").drop(1)
        .map { row -> Regex("<t[hd][^>]*>(.*?)</t[hd]>", RegexOption.DOT_MATCHES_ALL).findAll(row).map { it.groupValues[1] }.toList() }

    private val table = SheetTable(
        header = persistentListOf(text("Student"), text("%")),
        rows = persistentListOf(
            persistentListOf(text("Jörg"), formatted("87.7")),
            persistentListOf(text("Ana"), text("")),
        ),
    )

    @Test
    fun csv_has_the_header_first_and_the_form_of_the_dialect() {
        assertEquals("\uFEFFStudent;%\r\nJörg;\"87,7\"\r\nAna;\r\n", sut.csv(table, CsvDialect.Semicolon))
        assertEquals("\uFEFFStudent,%\r\nJörg,87.7\r\nAna,\r\n", sut.csv(table, CsvDialect.Comma))
    }

    @Test
    fun html_and_tsv_have_the_same_cells_with_the_separator_of_the_dialect() {
        assertEquals(listOf(listOf("Student", "%"), listOf("Jörg", "87,7"), listOf("Ana", "")), htmlCells(table, CsvDialect.Semicolon))
        assertEquals(listOf("Jörg", "87.7"), htmlCells(table, CsvDialect.Comma)[1])
        assertEquals("Student\t%\nJörg\t87,7\nAna\t", sut.tsv(table, CsvDialect.Semicolon))
        assertEquals("Student\t%\nJörg\t87.7\nAna\t", sut.tsv(table, CsvDialect.Comma))
    }

    @Test
    fun html_is_one_table_with_header_and_body() {
        val html = sut.html(table, CsvDialect.Comma)

        assertTrue(html.startsWith("<table ") && html.endsWith("</table>"), html)
        assertEquals(2, Regex("<th ").findAll(html).count())
        assertEquals(4, Regex("<td ").findAll(html).count())
        assertTrue(html.indexOf("</thead>") in html.indexOf("Student")..html.indexOf("Jörg"), html)
    }

    @Test
    fun grade_names_which_look_like_a_number_or_date_stay_as_they_are_when_copied() {
        val names = listOf("1,0", "1.0", "2+", "12.10.2026", "50%")
        val grades = SheetTable(persistentListOf(text("Grade")), persistentListOf(*names.map { persistentListOf(text(it)) }.toTypedArray()))

        CsvDialect.entries.forEach { dialect ->
            assertEquals(names, htmlCells(grades, dialect).drop(1).flatten(), "$dialect")
            assertEquals(names, sut.tsv(grades, dialect).lines().drop(1), "$dialect")
        }
        assertEquals(
            listOf("Grade", "\"1,0\"", "'1.0", "'2+", "'12.10.2026", "'50%", ""),
            sut.csv(grades, CsvDialect.Semicolon).removePrefix("\uFEFF").split("\r\n"),
        )
    }

    @Test
    fun a_formula_is_guarded_where_a_spreadsheet_may_read_it() {
        val name = SheetTable(persistentListOf(text("+a")), persistentListOf(persistentListOf(text("=1+1"))))

        assertEquals("'+a\n'=1+1", sut.tsv(name, CsvDialect.Comma))
        assertEquals("\uFEFF'+a\r\n'=1+1\r\n", sut.csv(name, CsvDialect.Comma))
        assertEquals(listOf(listOf("+a"), listOf("=1+1")), htmlCells(name, CsvDialect.Comma))
    }

    @Test
    fun what_the_app_wrote_itself_is_never_guarded() {
        val values = SheetTable(persistentListOf(text("x")), persistentListOf(persistentListOf(formatted("-1"), formatted("1-2"))))

        assertEquals("x\n-1\t1-2", sut.tsv(values, CsvDialect.Comma))
        assertEquals("\uFEFFx\r\n-1,1-2\r\n", sut.csv(values, CsvDialect.Comma))
    }

    @Test
    fun html_escapes_what_would_be_markup() {
        val markup = SheetTable(persistentListOf(text("<b>")), persistentListOf(persistentListOf(text("A & \"B\" 'C' </td>"))))

        assertEquals(
            listOf(listOf("&lt;b&gt;"), listOf("A &amp; &quot;B&quot; &#39;C&#39; &lt;/td&gt;")),
            htmlCells(markup, CsvDialect.Comma),
        )
    }

    @Test
    fun a_tab_or_line_break_in_a_name_does_not_split_its_cell() {
        val broken = SheetTable(persistentListOf(text("a\tb")), persistentListOf(persistentListOf(text("c\r\nd"))))

        assertEquals("a b\nc  d", sut.tsv(broken, CsvDialect.Comma))
    }
}
