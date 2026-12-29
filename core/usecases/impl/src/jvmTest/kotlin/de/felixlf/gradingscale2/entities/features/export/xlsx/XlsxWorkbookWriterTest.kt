package de.felixlf.gradingscale2.entities.features.export.xlsx

import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.TableCell
import kotlinx.collections.immutable.toImmutableList
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class XlsxWorkbookWriterTest {
    private val sut = XlsxWorkbookWriter()

    private fun text(value: String): TableCell = TableCell.Text(value)

    private fun grade(value: String): TableCell = TableCell.Grade(value)

    private fun number(value: String): TableCell = TableCell.Number(value)

    private fun points(value: String): TableCell = TableCell.Number(value, isMinimum = true)

    private fun percent(value: String): TableCell = TableCell.Number(value, isMinimum = true, isPercent = true)

    private fun table(header: List<String>, vararg rows: List<TableCell>) = SheetTable(
        header = header.map(::text).toImmutableList(),
        rows = rows.map { it.toImmutableList() }.toImmutableList(),
    )

    private fun read(table: SheetTable, name: String = "test") = ReadWorkbook(sut.write(table, name).content)

    @Test
    fun the_file_is_named_and_typed_as_a_workbook() {
        val file = sut.write(table(listOf("a")), "9b grades")

        assertEquals("9b grades.xlsx", file.name)
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", file.mimeType)
    }

    @Test
    fun the_same_table_gives_the_same_bytes() {
        val table = table(listOf("Name", "Grade"), listOf(text("Ana"), grade("1,0")))

        assertContentEquals(sut.write(table, "a").content, sut.write(table, "a").content)
    }

    @Test
    fun the_package_has_seven_parts_which_parse_and_belong_together() {
        val workbook = read(table(listOf("Name", "Grade"), listOf(text("Ana"), grade("2"))))

        val names = listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/worksheets/sheet1.xml",
            "xl/styles.xml",
            "xl/sharedStrings.xml",
        )
        assertEquals(names, workbook.parts.keys.toList())
        names.forEach { workbook.root(it) }
        val overrides = workbook.elements("[Content_Types].xml", "Override").map { it.getAttribute("PartName") }
        assertEquals(names.filter { it.startsWith("xl/") && !it.endsWith(".rels") }.map { "/$it" }.toSet(), overrides.toSet())
        assertEquals(
            listOf("xl/workbook.xml"),
            workbook.elements("_rels/.rels", "Relationship").map { it.getAttribute("Target") },
        )
        val targets = workbook.elements("xl/_rels/workbook.xml.rels", "Relationship")
            .associate { it.getAttribute("Id") to "xl/${it.getAttribute("Target")}" }
        assertTrue(workbook.parts.keys.containsAll(targets.values), "$targets")
        val sheet = workbook.elements("xl/workbook.xml", "sheet").single()
        val relationId = sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
        assertEquals("xl/worksheets/sheet1.xml", targets[relationId])
    }

    @Test
    fun every_text_comes_back_as_it_was_typed() {
        val texts = listOf(
            "Jörg", "O'Neil & <Söhne> \"x\"", "\uD83D\uDE00", "=1+1", "'x", "  two  spaces ", "line\nbreak", "tab\there",
            "_x0041_", "_x0041_x0042_", "]]>", "007", "2", "Jörg",
        )
        val workbook = read(table(listOf("Name"), *texts.map { listOf(text(it)) }.toTypedArray()))

        assertEquals(texts, texts.indices.map { workbook.textAt("A${it + 2}") })
    }

    @Test
    fun each_text_is_stored_once_and_counted() {
        val workbook = read(table(listOf("Name", "Grade"), listOf(text("Ana"), grade("2+")), listOf(text("Ana"), grade("2+"))))

        val sst = workbook.root("xl/sharedStrings.xml")
        assertEquals("6", sst.getAttribute("count"))
        assertEquals("4", sst.getAttribute("uniqueCount"))
        assertEquals(listOf("Name", "Grade", "Ana", "2+"), workbook.sharedStrings)
        assertTrue(
            workbook.elements("xl/sharedStrings.xml", "t")
                .all { it.getAttributeNS("http://www.w3.org/XML/1998/namespace", "space") == "preserve" },
        )
    }

    @Test
    fun grades_are_numbers_only_where_nothing_of_them_is_lost() {
        val workbook = read(
            table(
                listOf("2", "a", "b", "c", "d", "e"),
                listOf(text("007"), grade("2+"), grade("3-"), grade("2"), grade("1,3"), grade("1,0")),
            ),
        )

        assertEquals("2", workbook.textAt("A1"))
        assertEquals("007", workbook.textAt("A2"))
        assertEquals("2+", workbook.textAt("B2"))
        assertEquals("3-", workbook.textAt("C2"))
        assertEquals("2", workbook.numberAt("D2"))
        assertNull(workbook.formatAt("D2"))
        assertEquals("1.3", workbook.numberAt("E2"))
        assertNull(workbook.formatAt("E2"))
        assertEquals("1.0", workbook.numberAt("F2"))
        assertEquals("0.0", workbook.formatAt("F2"))
        assertTrue(workbook.elements("xl/worksheets/sheet1.xml", "f").isEmpty())
    }

    @Test
    fun thresholds_are_numbers_which_show_their_signs() {
        val workbook = read(table(listOf("Grade", "Points", "%"), listOf(grade("1"), points("32.5"), percent("81.5"))))

        assertEquals("32.5", workbook.numberAt("B2"))
        assertEquals("\"≥ \"0.0", workbook.formatAt("B2"))
        assertEquals("0.815", workbook.numberAt("C2"))
        assertEquals("\"≥ \"0.0%", workbook.formatAt("C2"))
    }

    @Test
    fun titles_are_bold_and_the_first_column_stands_left() {
        val workbook = read(table(listOf("Name", "Grade"), listOf(text("Ana"), grade("2"))))

        val cells = workbook.cells.keys
        assertEquals(listOf("A1" to true, "B1" to true, "A2" to false, "B2" to false), cells.map { it to workbook.isBoldAt(it) })
        assertEquals(listOf("left", "center", "left", "center"), workbook.cells.keys.map(workbook::sideAt))
        workbook.cells.keys.forEach { assertEquals(listOf("1", "1", "1"), workbook.applyFlagsAt(it), it) }
    }

    @Test
    fun the_first_style_is_plain_for_cells_which_a_teacher_fills_later() {
        val workbook = read(table(listOf("Name")))
        val styles = workbook.elements("xl/styles.xml", "cellXfs").single()
        val plain = styles.firstChild as org.w3c.dom.Element

        assertEquals("0", plain.getAttribute("numFmtId"))
        assertEquals("0", plain.getAttribute("fontId"))
        assertNull(plain.firstChild)
        assertEquals(styles.childNodes.length.toString(), styles.getAttribute("count"))
    }

    @Test
    fun an_empty_cell_is_missing_and_the_next_one_keeps_its_column() {
        val workbook = read(table(listOf("Name", "%", "Grade"), listOf(text("Ana"), text(""), grade("2"))))

        assertEquals(listOf("A1", "B1", "C1", "A2", "C2"), workbook.cells.keys.toList())
        assertEquals("2", workbook.numberAt("C2"))
    }

    @Test
    fun a_table_without_rows_is_its_title_row() {
        val workbook = read(table(listOf("Name", "Grade")))

        assertEquals(listOf("A1", "B1"), workbook.cells.keys.toList())
        assertEquals("A1:B1", workbook.elements("xl/worksheets/sheet1.xml", "dimension").single().getAttribute("ref"))
    }

    @Test
    fun the_27th_column_is_AA() {
        val workbook = read(table(List(27) { "c$it" }, List(27) { number("$it") }))

        assertEquals("26", workbook.numberAt("AA2"))
        assertEquals("A1:AA2", workbook.elements("xl/worksheets/sheet1.xml", "dimension").single().getAttribute("ref"))
        assertEquals(27, workbook.elements("xl/worksheets/sheet1.xml", "col").size)
    }

    @Test
    fun the_title_row_and_the_first_column_are_frozen() {
        val pane = read(table(listOf("Name"))).elements("xl/worksheets/sheet1.xml", "pane").single()

        assertEquals(
            listOf("1", "1", "B2", "frozen"),
            listOf("xSplit", "ySplit", "topLeftCell", "state").map(pane::getAttribute),
        )
    }

    @Test
    fun rows_and_columns_are_numbered_from_one() {
        val workbook = read(table(listOf("Name", "Grade"), listOf(text("Maximilian Mustermann"), grade("2"))))

        val rows = workbook.elements("xl/worksheets/sheet1.xml", "row").map { it.getAttribute("r") }
        val columns = workbook.elements("xl/worksheets/sheet1.xml", "col")
            .map { column -> listOf("min", "max", "width").map(column::getAttribute) }
        assertEquals(listOf("1", "2"), rows)
        assertEquals(listOf(listOf("1", "1", "23"), listOf("2", "2", "8")), columns)
    }

    @Test
    fun own_number_formats_are_listed_only_if_there_are_any() {
        val plain = read(table(listOf("Name"), listOf(text("Ana"))))
        val formatted = read(table(listOf("Name", "Grade"), listOf(text("Ana"), grade("1,0"))))

        assertTrue(plain.elements("xl/styles.xml", "numFmts").isEmpty())
        assertEquals("1", formatted.elements("xl/styles.xml", "numFmts").single().getAttribute("count"))
    }

    @Test
    fun the_sheet_is_named_after_the_file_as_far_as_excel_allows() {
        val name = "Essay: \"my town\" & <co> 9b, second try"
        val sheet = read(table(listOf("a")), name).elements("xl/workbook.xml", "sheet").single()

        assertEquals("Essay- \"my town\" & <co> 9b, sec", sheet.getAttribute("name"))
    }

    /** For a look with other readers: LibreOffice, openpyxl, the schemas, and by hand Excel and OpenOffice. */
    @Test
    fun sample_workbooks_are_written() {
        val folder = File("build/xlsx-samples").apply { mkdirs() }

        val files = samples().map { (name, table) ->
            sut.write(table, name).also { File(folder, it.name).writeBytes(it.content) }
        }

        assertEquals(files.size, folder.list()?.count { name -> files.any { it.name == name } })
    }

    /** Invented pupils. The tables have the columns and cell kinds of the export windows. */
    private fun samples(): List<Pair<String, SheetTable>> = listOf(
        "Spanish oral exam 9b" to table(
            listOf("Student", "Range", "Word choice", "Accents", "%", "Grade"),
            listOf(text("Anna Becker"), grade("2+"), grade("1"), grade("2"), number("87.7"), grade("2+")),
            listOf(text("Emre Yılmaz"), grade("3"), grade("3-"), grade("2"), number("76.4"), grade("3")),
            listOf(text("Jonas Weber"), text(""), text(""), text(""), text(""), text("")),
            listOf(text("Lena Hoffmann"), grade("1"), grade("2+"), grade("2"), number("91"), grade("1-")),
            listOf(text("Paul Schneider"), grade("4"), grade("3"), grade("4"), number("58"), grade("4")),
        ),
        "9b grades" to table(
            listOf("Student", "Oral exam", "Oral exam %", "Vocabulary test", "Vocabulary test %"),
            listOf(text("Anna Becker"), grade("2+"), number("87.7"), grade("1,0"), number("98")),
            listOf(text("Emre Yılmaz"), grade("3"), number("76.4"), grade("1,3"), number("93.5")),
            listOf(text("Jonas Weber"), text(""), text(""), grade("2,7"), number("71")),
            listOf(text("Zoë O'Neil"), grade("1"), number("95"), text(""), text("")),
        ),
        "Physics test 30 points" to table(
            listOf("Grade", "Points needed", "Min. percentage"),
            listOf(grade("1"), points("27"), percent("90")),
            listOf(grade("2+"), points("24.45"), percent("81.5")),
            listOf(grade("3"), points("18"), percent("60")),
            listOf(grade("4"), points("12.5"), percent("41.67")),
            listOf(grade("6"), points("0"), percent("0")),
        ),
        "Physics test 30 points ranges" to table(
            listOf("Grade", "Points needed", "Min. percentage"),
            listOf(grade("1"), text("27 – 30"), text("90% – 100%")),
            listOf(grade("2+"), text("24,45 – 27"), text("81,5% – 90%")),
            listOf(grade("6"), text("0 – 12,5"), text("0% – 41,67%")),
        ),
        "special characters" to table(
            listOf("Name", "Grade"),
            listOf(text("O'Neil & <Söhne> \"x\""), grade("=1+1")),
            listOf(text("  two  spaces and \uD83D\uDE00"), grade("007")),
            listOf(text("line\nbreak _x0041_x0042_"), grade("12.10.2026")),
        ),
    )
}
