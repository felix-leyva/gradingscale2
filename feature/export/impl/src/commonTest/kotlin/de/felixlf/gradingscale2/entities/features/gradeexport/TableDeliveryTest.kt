package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.texts
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TableDeliveryTest {
    private val run = ExportTestRun()
    private val table = EvaluationTable.of(
        evaluation("e", student("Ana")),
        showsCriteria = false,
        texts,
        GradesFixtures.rounding(ShownDecimals.Two),
    )
    private val lines = "[[Name, Prozent, Note], [Ana, , ]]"

    @Test
    fun the_file_is_what_the_workbook_writer_made_of_the_table() = runTest {
        run.delivery.save(table, "a")

        val file = run.savedFiles.single()
        assertEquals("a.xlsx", file.name)
        assertEquals("application/x-test", file.mimeType)
        assertEquals("book $lines", file.content.decodeToString())
    }

    @Test
    fun the_message_claims_no_more_than_the_platform_knows() = runTest {
        val messages = mapOf(
            SavedPlace.Chosen to listOf("saved"),
            SavedPlace.Downloads to listOf("downloading"),
            SavedPlace.Shared to emptyList(),
        )
        messages.forEach { (place, expected) ->
            run.messages.clear()
            run.saveResult = ExportSaveResult.Saved(place)

            assertEquals(TableExportOutcome.Delivered, run.delivery.save(table, "a"), "$place")
            assertEquals(expected, run.messages, "$place")
        }
    }

    @Test
    fun a_cancelled_dialog_is_no_error_and_every_other_stop_is() = runTest {
        ExportSaveStop.entries.forEach { stop ->
            val stopped = ExportSaveResult.Stopped(stop, isOlderFileIncomplete = true)
            run.saveResult = stopped

            val expected = if (stop == ExportSaveStop.Cancelled) {
                TableExportOutcome.Cancelled
            } else {
                TableExportOutcome.Failed(TableExportError.NotSaved(stopped))
            }
            assertEquals(expected, run.delivery.save(table, "a"), "$stop")
        }
        assertEquals(emptyList(), run.messages)
    }

    @Test
    fun only_the_hint_about_a_blocked_download_stays_longer() = runTest {
        listOf(SavedPlace.Chosen, SavedPlace.Downloads, SavedPlace.Shared).forEach { place ->
            run.saveResult = ExportSaveResult.Saved(place)
            run.delivery.save(table, "a")
        }
        run.delivery.copy(table, ',')

        assertEquals(listOf("saved", "downloading", "copied"), run.messages)
        assertEquals(listOf("downloading"), run.longMessages)
    }

    @Test
    fun a_copy_is_html_and_plain_text_together() = runTest {
        assertEquals(TableExportOutcome.Delivered, run.delivery.copy(table, ','))

        assertEquals(listOf(listOf("html , $lines", "tsv , $lines")), run.copies)
        assertEquals(listOf("copied"), run.messages)
    }

    @Test
    fun a_refused_clipboard_is_an_error() = runTest {
        run.canCopy = false

        assertEquals(TableExportOutcome.Failed(TableExportError.NotCopied), run.delivery.copy(table, '.'))
        assertEquals(emptyList(), run.messages)
    }
}
