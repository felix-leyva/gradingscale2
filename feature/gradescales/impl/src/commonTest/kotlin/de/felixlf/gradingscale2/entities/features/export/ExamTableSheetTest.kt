package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamTableSheetTest {
    private val headers = TableHeaders("Note", "Punkte", "%")
    private val rows = listOf(
        ExamTableRow("2+", minPoints = 32.5, maxPoints = 37.0, minPercentage = 0.815, maxPercentage = 0.925),
        ExamTableRow("6", minPoints = 0.0, maxPoints = 12.0, minPercentage = 0.0, maxPercentage = 0.3),
    )

    @Test
    fun aRange_hasBothEnds() = assertEquals(
        SheetTable(
            header = persistentListOf(TableCell.Text("Note"), TableCell.Text("Punkte"), TableCell.Text("%")),
            rows = persistentListOf(
                persistentListOf(TableCell.Text("2+"), TableCell.Formatted("32.5 – 37"), TableCell.Formatted("81.5% – 92.5%")),
                persistentListOf(TableCell.Text("6"), TableCell.Formatted("0 – 12"), TableCell.Formatted("0% – 30%")),
            ),
        ),
        ExamTableSheet.of(rows, TableExportOptions(showAsRange = true), headers),
    )

    @Test
    fun withoutRangeAndPercentage_theFewestPointsAreLeft() = assertEquals(
        SheetTable(
            header = persistentListOf(TableCell.Text("Note"), TableCell.Text("Punkte")),
            rows = persistentListOf(
                persistentListOf(TableCell.Text("6"), TableCell.Formatted("≥ 0")),
                persistentListOf(TableCell.Text("2+"), TableCell.Formatted("≥ 32.5")),
            ),
        ),
        ExamTableSheet.of(rows.reversed(), TableExportOptions(includePercentage = false, showAsRange = false), headers),
    )

    @Test
    fun aThreshold_hasItsPercentage() =
        assertEquals("≥ 81.5%", ExamTableTexts.percentage(rows.first(), showAsRange = false))
}
