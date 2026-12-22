package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus.Failed
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus.Pending
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus.Saved
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NameDraftTest {
    /** The names the field shows while the saved names of [draft] are reported one after the other. */
    private fun shownAfter(draft: NameDraft, vararg reports: String): List<String> =
        reports.runningFold<String, Pair<String, NameDraft?>>(draft.name to draft) { (_, current), report ->
            val next = current?.after(report, Saved)
            (next?.name ?: report) to next
        }.drop(1).map { it.first }

    @Test
    fun saved_staysUntilReported_thenTheStoredNameWins() {
        val draft = NameDraft("9b", "9c")
        assertEquals(draft, draft.after("9b", Saved))
        assertNull(draft.after("9c", Saved))
        assertEquals(listOf("9c", "9c", "9b"), shownAfter(draft, "9b", "9c", "9b"))
    }

    @Test
    fun blankName_isADraftLikeAnyOther() {
        assertEquals("", NameDraft("9b", "").after("9b", Saved)?.name)
        assertNull(NameDraft("9b", "").after("", Saved))
    }

    @Test
    fun notSaved_alwaysStays() {
        listOf(Pending, Failed).forEach { status ->
            listOf("9b", "9c", "9d").forEach { stored ->
                assertEquals("9c", NameDraft("9b", "9c").after(stored, status)?.name, "$stored, $status")
            }
        }
    }

    @Test
    fun otherScreensName_winsOnceSaved() {
        assertNull(NameDraft("9b", "9c").after("9d", Saved))
        assertNull(NameDraft("9b", "9bx").typed("9b").after("9d", Saved))
    }

    @Test
    fun typeAndDelete_lateReports_neverBringTheLetterBack() {
        val backToStored = NameDraft("9b", "9bx").typed("9b")
        assertEquals(listOf("9b", "9b", "9b"), shownAfter(backToStored, "9b", "9bx", "9b"))
        // The repeated name is not the stored one: its first report is not the last one.
        val backToTyped = NameDraft("9b", "9c").typed("9cd").typed("9c")
        assertEquals(listOf("9c", "9c", "9c"), shownAfter(backToTyped, "9c", "9cd", "9c"))
    }

    /** The database may skip reports; what lies before a reported name cannot be a late answer any more. */
    @Test
    fun reportedNames_areForgotten() {
        val draft = NameDraft("9b", "9c").typed("9cd").typed("9cde")
        val afterSkipped = draft.after("9cd", Pending)
        assertEquals("9cde", afterSkipped?.name)
        assertNull(afterSkipped?.after("9b", Saved))
    }
}
