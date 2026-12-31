package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SheetTableFormatterImplTest {
    private val sut = SheetTableFormatterImpl()

    private fun text(value: String) = TableCell.Text(value)

    private fun number(value: String) = TableCell.Number(value)

    /** The texts of the cells, row by row, header first. */
    private fun htmlCells(table: SheetTable, separator: Char): List<List<String>> = sut.html(table, separator)
        .split("<tr").drop(1)
        .map { row -> Regex("<t[hd][^>]*>(.*?)</t[hd]>", RegexOption.DOT_MATCHES_ALL).findAll(row).map { it.groupValues[1] }.toList() }

    private val table = SheetTable(
        header = persistentListOf(text("Student"), text("%")),
        rows = persistentListOf(
            persistentListOf(text("Jörg"), number("87.7")),
            persistentListOf(text("Ana"), text("")),
        ),
    )

    @Test
    fun html_and_tsv_have_the_same_cells_with_the_separator_of_the_device() {
        assertEquals(listOf(listOf("Student", "%"), listOf("Jörg", "87,7"), listOf("Ana", "")), htmlCells(table, ','))
        assertEquals(listOf("Jörg", "87.7"), htmlCells(table, '.')[1])
        assertEquals("Student\t%\nJörg\t87,7\nAna\t", sut.tsv(table, ','))
        assertEquals("Student\t%\nJörg\t87.7\nAna\t", sut.tsv(table, '.'))
    }

    @Test
    fun a_separator_which_is_no_comma_gives_a_point() {
        assertEquals("Student\t%\nJörg\t87.7\nAna\t", sut.tsv(table, '٫'))
    }

    @Test
    fun html_is_one_table_with_header_and_body() {
        val html = sut.html(table, '.')

        assertTrue(html.startsWith("<table ") && html.endsWith("</table>"), html)
        assertEquals(2, Regex("<th ").findAll(html).count())
        assertEquals(4, Regex("<td ").findAll(html).count())
        assertTrue(html.indexOf("</thead>") in html.indexOf("Student")..html.indexOf("Jörg"), html)
    }

    @Test
    fun no_cell_has_more_padding_beside_its_words_than_writer_leaves_room_for() {
        assertPaddingLeavesRoomForTheWords(sut.html(table, '.'), cells = 6)
    }

    @Test
    fun thresholds_keep_their_signs_and_follow_the_separator() {
        val thresholds = SheetTable(
            persistentListOf(text("x")),
            persistentListOf(persistentListOf(TableCell.Number("81.5", isMinimum = true, isPercent = true))),
        )

        assertEquals("x\n≥ 81,5%", sut.tsv(thresholds, ','))
        assertEquals("≥ 81.5%", htmlCells(thresholds, '.')[1].single())
    }

    @Test
    fun grades_which_look_like_a_number_or_date_stay_as_they_are_when_copied() {
        val names = listOf("1,0", "1.0", "2+", "12.10.2026", "50%")
        val grades = SheetTable(
            persistentListOf(text("Grade")),
            persistentListOf(*names.map { persistentListOf<TableCell>(TableCell.Grade(it)) }.toTypedArray()),
        )

        listOf(',', '.').forEach { separator ->
            assertEquals(names, htmlCells(grades, separator).drop(1).flatten(), "$separator")
            assertEquals(names, sut.tsv(grades, separator).lines().drop(1), "$separator")
        }
    }

    @Test
    fun a_formula_is_guarded_in_tsv_also_as_a_grade() {
        val formulas = SheetTable(
            persistentListOf(text("+a")),
            persistentListOf(persistentListOf<TableCell>(text("=1+1")), persistentListOf(TableCell.Grade("-1"))),
        )

        assertEquals("'+a\n'=1+1\n'-1", sut.tsv(formulas, '.'))
        assertEquals(listOf(listOf("+a"), listOf("=1+1"), listOf("-1")), htmlCells(formulas, '.'))
    }

    @Test
    fun what_the_app_wrote_itself_is_never_guarded() {
        val values = SheetTable(persistentListOf(text("x")), persistentListOf(persistentListOf<TableCell>(number("-1"), number("2"))))

        assertEquals("x\n-1\t2", sut.tsv(values, '.'))
    }

    @Test
    fun html_escapes_what_would_be_markup() {
        val markup = SheetTable(persistentListOf(text("<b>")), persistentListOf(persistentListOf(text("A & \"B\" 'C' </td>"))))

        assertEquals(
            listOf(listOf("&lt;b&gt;"), listOf("A &amp; &quot;B&quot; &#39;C&#39; &lt;/td&gt;")),
            htmlCells(markup, '.'),
        )
    }

    @Test
    fun a_tab_or_line_break_in_a_name_does_not_split_its_cell() {
        val broken = SheetTable(persistentListOf(text("a\tb")), persistentListOf(persistentListOf(text("c\r\nd"))))

        assertEquals("a b\nc  d", sut.tsv(broken, '.'))
    }
}
