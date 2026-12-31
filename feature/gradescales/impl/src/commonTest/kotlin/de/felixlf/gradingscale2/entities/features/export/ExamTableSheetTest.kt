package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamTableSheetTest {
    private val headers = TableHeaders("Note", "Punkte", "%")
    private val rows = listOf(
        ExamTableRow("2+", minPointsText = "32.5", maxPointsText = "37", minPercentage = 0.815, maxPercentage = 0.925),
        ExamTableRow("6", minPointsText = "0", maxPointsText = "12", minPercentage = 0.0, maxPercentage = 0.3),
    )

    private fun sheet(options: TableExportOptions, rows: List<ExamTableRow> = this.rows, separator: Char = '.') =
        ExamTableSheet.of(rows, options, headers, separator)

    private fun texts(vararg texts: String) = texts.map(TableCell::Text).toPersistentList()

    @Test
    fun aRange_hasBothEnds_asOneText() = assertEquals(
        SheetTable(
            header = texts("Note", "Punkte", "%"),
            rows = persistentListOf(
                persistentListOf(TableCell.Grade("2+"), TableCell.Text("32.5 – 37"), TableCell.Text("81.5% – 92.5%")),
                persistentListOf(TableCell.Grade("6"), TableCell.Text("0 – 12"), TableCell.Text("0% – 30%")),
            ),
        ),
        sheet(TableExportOptions(showAsRange = true)),
    )

    @Test
    fun aRange_hasTheCommaOfTheDevice_andOnlyACommaChangesThePoint() {
        val range = TableExportOptions(showAsRange = true)

        assertEquals(
            persistentListOf(TableCell.Grade("2+"), TableCell.Text("32,5 – 37"), TableCell.Text("81,5% – 92,5%")),
            sheet(range, separator = ',').rows.first(),
        )
        assertEquals(sheet(range), sheet(range, separator = '٫'))
    }

    @Test
    fun withoutRangeAndPercentage_theFewestPointsAreLeft() = assertEquals(
        SheetTable(
            header = texts("Note", "Punkte"),
            rows = persistentListOf(
                persistentListOf(TableCell.Grade("6"), TableCell.Number("0", isMinimum = true)),
                persistentListOf(TableCell.Grade("2+"), TableCell.Number("32.5", isMinimum = true)),
            ),
        ),
        sheet(TableExportOptions(includePercentage = false, showAsRange = false), rows.reversed(), separator = ','),
    )

    @Test
    fun aThreshold_isANumberWhichReadsAsInThePreview() {
        val cells = sheet(TableExportOptions(showAsRange = false), separator = ',').rows.first()

        assertEquals(TableCell.Number("81.5", isMinimum = true, isPercent = true), cells[2])
        assertEquals(
            listOf(ExamTableTexts.points(rows.first(), false), ExamTableTexts.percentage(rows.first(), false)),
            cells.drop(1).map { it.text },
        )
        assertEquals("≥ 81.5%", ExamTableTexts.percentage(rows.first(), showAsRange = false))
    }
}
