package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.archived8b
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.lena
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.mia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.sofia
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withMembers
import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.complete
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.details
import de.felixlf.gradingscale2.entities.features.classes.students.StudentsTestFixtures.summary
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.classes.StudentDetails
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AllStudentsUIStateBuilderTest {
    private fun stored(
        selected: SelectedStudentStored = SelectedStudentStored.None,
        vararg extra: Student,
    ) = AllStudentsStored(students(*extra), summaries(), selected)

    private fun of(
        stored: AllStudentsStored?,
        local: AllStudentsLocalState = AllStudentsLocalState(),
        status: NameSaveStatus = NameSaveStatus.Saved,
        rounding: ResultRounding = CalculationStrategies.defaultRounding,
    ) = AllStudentsUIStateBuilder.of(stored, local, status, rounding)

    private fun open(
        details: StudentDetails,
        local: AllStudentsLocalState = AllStudentsLocalState(selectedId = details.student.id),
        rounding: ResultRounding = CalculationStrategies.defaultRounding,
    ) = of(stored(SelectedStudentStored.Found(details.student.id, details)), local, rounding = rounding)

    @Test
    fun builder_nothingStored_loading() {
        assertEquals(AllStudentsUIState.Loading, of(null))
    }

    @Test
    fun search_trimmedCaseInsensitive_distractorsFirst() {
        val state = of(stored(), AllStudentsLocalState(query = "  LENA "))
        // Jonas Weber comes before Lena Hoffmann in the A–Z input and must be filtered out.
        assertEquals(listOf("lena"), state.rows.map { it.studentId })
        assertEquals(4, state.totalCount)
        assertEquals("  LENA ", state.query)
    }

    @Test
    fun search_middleOfName_matches() {
        assertEquals(listOf("mia"), of(stored(), AllStudentsLocalState(query = "koc")).rows.map { it.studentId })
    }

    @Test
    fun search_blank_allInUseCaseOrder() {
        val state = of(stored(), AllStudentsLocalState(query = "   "))
        assertEquals(listOf("jonas", "lena", "mia", "sofia"), state.rows.map { it.studentId })
        assertFalse(state.hasNoMatch)
    }

    @Test
    fun search_noMatch_flagged() {
        val state = of(stored(), AllStudentsLocalState(query = "Zoe"))
        assertTrue(state.rows.isEmpty())
        assertTrue(state.hasNoMatch)
        assertFalse(state.hasNoStudents)
    }

    @Test
    fun builder_noStudents_notANoMatch() {
        val state = of(AllStudentsStored(persistentListOf(), summaries(), SelectedStudentStored.None), AllStudentsLocalState(query = "x"))
        assertTrue(state.hasNoStudents)
        assertFalse(state.hasNoMatch)
    }

    @Test
    fun rows_classesText_activeOnly_nullForNoClassOrArchivedOnly() {
        val otto = Student("otto", "Otto Archived")
        val classes = listOf(archived8b.withMembers("mia", "otto"), ClassesTestFixtures.nineB, ClassesTestFixtures.club)
        val state = of(AllStudentsStored(students(otto, classes = classes), summaries(classes), SelectedStudentStored.None))
        val byId = state.rows.associateBy { it.studentId }
        // Mia's archived 8b comes first in her classes and is hidden.
        assertEquals("9b · Spanish club", byId.getValue("mia").classesText)
        assertNull(byId.getValue("lena").classesText)
        assertNull(byId.getValue("otto").classesText)
        assertEquals("MK", byId.getValue("mia").initials)
    }

    @Test
    fun builder_activeClassCount_excludesArchived() {
        assertEquals(2, of(stored()).activeClassCount)
    }

    @Test
    fun select_otherIdsDetails_loadingNeverPrevious() {
        val state = of(stored(SelectedStudentStored.Found("mia", details(mia))), AllStudentsLocalState(selectedId = "lena"))
        assertEquals("lena", state.selectedStudentId)
        assertNull(state.selected)
        assertEquals(listOf("lena"), state.rows.filter { it.isSelected }.map { it.studentId })
    }

    @Test
    fun select_loading_selectedNull() {
        val state = of(stored(SelectedStudentStored.Loading("mia")), AllStudentsLocalState(selectedId = "mia"))
        assertEquals("mia", state.selectedStudentId)
        assertNull(state.selected)
    }

    @Test
    fun select_detailsNull_deletedClosesSelection() {
        val state = of(stored(SelectedStudentStored.Found("mia", null)), AllStudentsLocalState(selectedId = "mia"))
        assertNull(state.selectedStudentId)
        assertNull(state.selected)
        assertTrue(state.rows.none { it.isSelected })
    }

    @Test
    fun chips_activeOnly_addToOptions_activeNonMembers() {
        val miaState = open(details(mia)).selected!!
        // 8b (archived) is first in Mia's classes and hidden.
        assertEquals(listOf("9b", "club"), miaState.classes.map { it.classId })
        assertEquals(listOf("9b", "Spanish club"), miaState.classes.map { it.name })
        assertTrue(miaState.addToOptions.isEmpty())
        // Sofia: archived 8b (a non-member, first in A–Z) and her own Spanish club are both excluded.
        assertEquals(listOf(StudentClassChip("9b", "9b")), open(details(sofia)).selected!!.addToOptions)
        assertEquals(0, open(details(lena)).selected!!.classCount)
    }

    @Test
    fun selected_nameDraftWins_statusAndDeletingPassedThrough() {
        val state = of(
            stored(SelectedStudentStored.Found("mia", details(mia))),
            AllStudentsLocalState(selectedId = "mia", nameDraft = NameDraft("Mia Koch", ""), isDeleting = true),
            NameSaveStatus.Failed,
        ).selected!!
        assertEquals("", state.name)
        assertTrue(state.isNameMissing)
        assertEquals(NameSaveStatus.Failed, state.saveStatus)
        assertTrue(state.isDeleting)
    }

    @Test
    fun deleteConfirmation_activeClassNames_confirmedCount() {
        val graded = details(mia, summary("e1", complete(0.9)), summary("e2", StudentGradingStatus.InProgress(1, 3)))
        val confirmation = open(graded, AllStudentsLocalState(selectedId = "mia", confirmCount = 3)).selected!!.deleteConfirmation
        assertEquals(DeleteConfirmation("Mia Koch", persistentListOf("9b", "Spanish club"), 3), confirmation)
        assertEquals(2, open(graded).selected!!.gradedEvaluationCount)
        assertNull(open(graded).selected!!.deleteConfirmation)
    }

    @Test
    fun deleteConfirmation_usesDraftName() {
        val local = AllStudentsLocalState(selectedId = "lena", nameDraft = NameDraft("Lena Hoffmann", "Lena H."), confirmCount = 1)
        assertEquals(DeleteConfirmation("Lena H.", persistentListOf(), 1), open(details(lena), local).selected!!.deleteConfirmation)
    }

    @Test
    fun evaluationItems_percentAndGradeAgree() {
        val items = open(
            details(
                mia,
                summary("a", complete(0.84)),
                summary("b", complete(0.80999)),
                summary("c", complete(0.8099999999999999)),
                summary("d", StudentGradingStatus.InProgress(3, 6)),
                summary("e", StudentGradingStatus.NotStarted),
                summary("f", null, rubricName = null, className = "8b"),
            ),
        ).selected!!.evaluations
        assertEquals(listOf("84", "80.99", "81", null, null, null), items.map { it.percentText })
        // 80.99 % is below the 81 % threshold: the grade below; the float sum that is 81 % reaches it.
        assertEquals(listOf("2", "3", "2", null, null, null), items.map { it.gradeName })
        assertEquals("Evaluation a", items[0].name)
        assertEquals("Oral exam, year 9", items[0].rubricName)
        assertNull(items[5].rubricName)
        assertEquals("8b", items[5].className)
        assertNull(items[5].status)
        assertEquals(StudentGradingStatus.InProgress(3, 6), items[3].status)
    }

    @Test
    fun evaluationItems_followTheChosenDecimals_withTheScaleOfTheirEvaluation() {
        val withoutThreshold = summary("c", complete(0.806)).copy(gradeScale = StudentsTestFixtures.scale.copy(grades = persistentListOf()))
        val student = details(mia, summary("a", complete(0.8766)), summary("b", complete(0.806)), withoutThreshold)
        fun items(decimals: ShownDecimals) =
            open(student, rounding = CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals))).selected!!.evaluations

        assertEquals(listOf<String?>("88", "80", "81"), items(ShownDecimals.Whole).map { it.percentText })
        assertEquals(listOf<String?>("87.7", "80.6", "80.6"), items(ShownDecimals.One).map { it.percentText })
        assertEquals(listOf<String?>("87.66", "80.6", "80.6"), items(ShownDecimals.Two).map { it.percentText })
        assertEquals(listOf<String?>("2", "3", "3"), items(ShownDecimals.Whole).map { it.gradeName })
    }

    @Test
    fun evaluationItems_bounds() {
        val items = open(details(mia, summary("a", complete(1.0)), summary("b", complete(0.0)))).selected!!.evaluations
        assertEquals(listOf("100", "0"), items.map { it.percentText })
        assertTrue(open(details(mia)).selected!!.hasNoEvaluations)
    }
}
