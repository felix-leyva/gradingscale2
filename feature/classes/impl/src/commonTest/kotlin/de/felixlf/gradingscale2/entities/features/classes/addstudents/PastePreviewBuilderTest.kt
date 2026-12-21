package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.BOARD_PASTE
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldStudents
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PastePreviewBuilderTest {
    private val students = addWorldStudents()
    private val sofiaClasses = StudentClassesLine.Active(persistentListOf("9a", "Spanish club"))

    private fun preview(text: String, overrides: Map<Int, String> = emptyMap()) =
        PastePreviewBuilder.of(
            nineB,
            students,
            AddStudentsDraft(pasteText = text, differentPersonRows = persistentMapOf(*overrides.toList().toTypedArray())),
        )

    @Test
    fun paste_rows_boardText_newNewExistingSkipped() {
        val preview = preview(BOARD_PASTE)

        assertEquals(
            listOf(
                PasteRowItem(0, "Nina Hartmann", PasteRowStatus.New(hasSameNameStudent = false)),
                PasteRowItem(1, "Ole Peters", PasteRowStatus.New(hasSameNameStudent = false)),
                PasteRowItem(2, "Sofia Wolf", PasteRowStatus.Existing("sofia", sofiaClasses)),
                PasteRowItem(3, "Jonas Weber", PasteRowStatus.Skipped),
            ),
            preview.rows,
        )
        assertEquals(
            listOf(4, 2, 1, 1, 3),
            listOf(preview.nameCount, preview.newCount, preview.existingCount, preview.skippedCount, preview.addCount),
        )
        assertTrue(preview.hasRows)
        assertEquals(BOARD_PASTE, preview.text)
    }

    @Test
    fun paste_rows_blankLinesSkipped_indicesFollowParser_caseInsensitiveSkip() {
        val preview = preview("\n   \nNina Hartmann\n\n  \nJONAS WEBER\n")

        assertEquals(
            listOf(
                PasteRowItem(0, "Nina Hartmann", PasteRowStatus.New(hasSameNameStudent = false)),
                PasteRowItem(1, "JONAS WEBER", PasteRowStatus.Skipped),
            ),
            preview.rows,
        )
    }

    @Test
    fun paste_rows_duplicateNewName_twoNewRows() {
        val preview = preview("Nina Hartmann\nNina Hartmann")
        assertEquals(2, preview.newCount)
        assertEquals(2, preview.addCount)
    }

    @Test
    fun paste_rows_twoPastedNamesakes_oneStored_existingThenNew() {
        val preview = preview("Sofia Wolf\nSofia Wolf")
        assertEquals(
            listOf(PasteRowStatus.Existing("sofia", sofiaClasses), PasteRowStatus.New(hasSameNameStudent = false)),
            preview.rows.map { it.status },
        )
    }

    @Test
    fun paste_rows_existingOnlyInArchivedClass_onlyArchivedLine() {
        assertEquals(
            PasteRowStatus.Existing("emre", StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26"))),
            preview("Emre Yilmaz").rows.single().status,
        )
        assertEquals(PasteRowStatus.Existing("lena", StudentClassesLine.None), preview("Lena Hoffmann").rows.single().status)
    }

    @Test
    fun paste_rows_emptyText_noRows() {
        val preview = preview("")
        assertFalse(preview.hasRows)
        assertEquals(
            listOf(0, 0, 0, 0, 0),
            listOf(preview.nameCount, preview.newCount, preview.existingCount, preview.skippedCount, preview.addCount),
        )
    }

    @Test
    fun paste_match_isWhatThePreviewShows() {
        val draft = AddStudentsDraft(pasteText = BOARD_PASTE)
        val match = PastePreviewBuilder.match(nineB, students, draft)
        val preview = PastePreviewBuilder.of(nineB, students, draft)

        assertEquals(listOf("Nina Hartmann", "Ole Peters"), match.newNames)
        assertEquals(listOf("sofia"), match.existingStudentIds)
        assertEquals(match.addCount, preview.addCount)
        assertEquals(match.rows.map { it.index to it.name }, preview.rows.map { it.index to it.name })
    }

    @Test
    fun paste_overrides_rowTwo_becomesNewWithNamesake() {
        val preview = preview(BOARD_PASTE, mapOf(2 to "Sofia Wolf"))
        assertEquals(PasteRowStatus.New(hasSameNameStudent = true), preview.rows[2].status)
        assertEquals(listOf(3, 0, 3), listOf(preview.newCount, preview.existingCount, preview.addCount))
    }

    @Test
    fun paste_overrides_firstOfTwoNamesakes_secondRowTakesTheFirstStudent() {
        val annaOld = Student("anna1", "Anna Becker")
        val annaNew = Student("anna2", "Anna Becker")
        val withAnnas = addWorldStudents(annaOld, annaNew)

        val plain = PastePreviewBuilder.of(nineB, withAnnas, AddStudentsDraft(pasteText = "Anna Becker\nAnna Becker"))
        assertEquals(listOf("anna1", "anna2"), plain.rows.map { (it.status as PasteRowStatus.Existing).studentId })

        val overridden = PastePreviewBuilder.of(
            nineB,
            withAnnas,
            AddStudentsDraft(pasteText = "Anna Becker\nAnna Becker", differentPersonRows = persistentMapOf(0 to "Anna Becker")),
        )
        assertEquals(PasteRowStatus.New(hasSameNameStudent = true), overridden.rows[0].status)
        assertEquals("anna1", (overridden.rows[1].status as PasteRowStatus.Existing).studentId)
    }
}
