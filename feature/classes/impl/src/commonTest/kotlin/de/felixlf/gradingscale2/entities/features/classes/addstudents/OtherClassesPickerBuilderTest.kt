package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.add8b
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addClub
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldClasses
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldStudents
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.addWorldSummaries
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineA
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withClasses
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withMembers
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OtherClassesPickerBuilderTest {
    private val students = addWorldStudents()
    private val summaries = addWorldSummaries()

    private fun picker(
        draft: AddStudentsDraft = AddStudentsDraft(),
        open: SchoolClass = nineB,
        classes: List<SchoolClass> = addWorldClasses,
    ) = OtherClassesPickerBuilder.of(open, addWorldStudents(classes = classes), addWorldSummaries(classes), draft)

    @Test
    fun filters_allClassesFirst_openClassExcluded_archivedLast_withCounts() {
        assertEquals("8b", summaries.first().schoolClass.id, "input order: the archived class comes first")
        val filters = picker().filters

        assertEquals(listOf(null, "9a", "club", "8b"), filters.map { it.classId })
        assertEquals(listOf(6, 3, 3, 1), filters.map { it.count })
        assertEquals(listOf(true, false, false, false), filters.map { it.isSelected })
        assertEquals(listOf(false, false, false, true), filters.map { it.isArchived })
        assertTrue(filters.first().isAllClasses)
    }

    @Test
    fun filters_chosenClass_selected_countsIgnoreSearch() {
        val filters = picker(AddStudentsDraft(filterClassId = "club", query = "zzz")).filters
        assertEquals(listOf(false, false, true, false), filters.map { it.isSelected })
        assertEquals(listOf(6, 3, 3, 1), filters.map { it.count })
    }

    @Test
    fun filters_deletedOrOpenClassId_resolvesToAllClasses() {
        assertTrue(picker(AddStudentsDraft(filterClassId = "gone")).filters.first().isSelected)
        assertTrue(picker(AddStudentsDraft(filterClassId = "9b")).filters.first().isSelected)
        assertEquals(6, picker(AddStudentsDraft(filterClassId = "gone")).candidates.size)
    }

    @Test
    fun filters_blankClassName_isNameMissing() {
        val unnamed = nineA.copy(name = "")
        val filters = picker(classes = listOf(add8b, unnamed, nineB, addClub)).filters
        assertTrue(filters.single { it.classId == "9a" }.isNameMissing)
        assertEquals(false, filters.first().isNameMissing)
    }

    @Test
    fun candidates_allClasses_membersNeverShown_studentsInNoClassIncluded_storedOrder() {
        val picker = picker()
        assertEquals(listOf("clara", "david", "emre", "lena", "sofia", "tim"), picker.candidates.map { it.studentId })
        assertEquals(2, picker.hiddenMemberCount)
        assertNull(picker.empty)
    }

    @Test
    fun candidates_filterClub_onlyItsNonMembers() {
        assertEquals(listOf("clara", "sofia", "tim"), picker(AddStudentsDraft(filterClassId = "club")).candidates.map { it.studentId })
    }

    @Test
    fun candidates_search_trimmedCaseInsensitiveContains() {
        assertEquals(listOf("sofia"), picker(AddStudentsDraft(query = "  sOf ")).candidates.map { it.studentId })
        assertEquals(6, picker(AddStudentsDraft(query = "   ")).candidates.size)
    }

    @Test
    fun candidates_classesLine_activeOnlyArchivedNone() {
        val byId = picker().candidates.associateBy { it.studentId }
        assertEquals(StudentClassesLine.Active(persistentListOf("9a", "Spanish club")), byId.getValue("sofia").classes)
        assertEquals(StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26")), byId.getValue("emre").classes)
        assertEquals(StudentClassesLine.None, byId.getValue("lena").classes)
    }

    @Test
    fun candidates_picksInOtherOrder_storedOrderKept_flagsSet() {
        val picker = picker(AddStudentsDraft(pickedIds = persistentSetOf("tim", "clara")))
        assertEquals(listOf("clara", "david", "emre", "lena", "sofia", "tim"), picker.candidates.map { it.studentId })
        assertEquals(listOf(true, false, false, false, false, true), picker.candidates.map { it.isSelected })
        assertEquals(2, picker.selectedCount)
    }

    @Test
    fun selectedCount_ignoresMembersAndUnknownIds_hiddenPicksStillCount() {
        val draft = AddStudentsDraft(pickedIds = persistentSetOf("jonas", "ghost", "david", "tim"), filterClassId = "club")
        assertEquals(2, picker(draft).selectedCount)
        assertEquals(listOf("david", "tim"), OtherClassesPickerBuilder.addableIds(nineB, students, draft))
    }

    @Test
    fun empty_queryWithoutMatch_noMatchTrimmed() {
        val picker = picker(AddStudentsDraft(query = " x "))
        assertEquals(OtherClassesEmpty.NoMatch("x"), picker.empty)
        assertTrue(picker.candidates.isEmpty())
    }

    @Test
    fun empty_everyoneAlreadyInTheOpenClass() {
        val full = nineB.withMembers("clara", "david", "emre", "jonas", "lena", "mia", "sofia", "tim")
        val classes = listOf(add8b, nineA, full, addClub)
        val picker = picker(open = full, classes = classes)
        assertEquals(OtherClassesEmpty.EveryoneAlreadyIn, picker.empty)
        assertEquals(8, picker.hiddenMemberCount)
    }

    @Test
    fun selectAll_onlyForOneChosenClassWithMoreThanOneCandidate() {
        assertNull(picker().selectAll, "All classes")
        assertNull(picker(AddStudentsDraft(filterClassId = "8b")).selectAll, "1 candidate")

        val withTim = nineB.withMembers("jonas", "mia", "tim")
        val classes = listOf(add8b, nineA, withTim, addClub)
        assertEquals(
            SelectAllItem("Spanish club", 2, isChecked = false),
            picker(AddStudentsDraft(filterClassId = "club"), withTim, classes).selectAll,
        )

        assertEquals(SelectAllItem("Spanish club", 3, isChecked = false), picker(AddStudentsDraft(filterClassId = "club")).selectAll)
        val allPicked = AddStudentsDraft(filterClassId = "club", pickedIds = persistentSetOf("clara", "sofia", "tim"))
        assertEquals(SelectAllItem("Spanish club", 3, isChecked = true), picker(allPicked).selectAll)
    }

    @Test
    fun isInPool_storedNonMembersOnly() {
        assertTrue(OtherClassesPickerBuilder.isInPool(nineB, students, "sofia"))
        assertEquals(false, OtherClassesPickerBuilder.isInPool(nineB, students, "jonas"))
        assertEquals(false, OtherClassesPickerBuilder.isInPool(nineB, students, "ghost"))
    }

    /** The canvas data of board 63 (14 students, open 9b): the filter counts the board shows. */
    @Test
    fun of_canvasBoard63_counts_8_7_3_0_clubCandidatesAndSelectAll() {
        val ids = listOf("anna", "clara", "david", "ella", "emre", "finn", "hannah", "jonas", "lena", "luca", "mia", "paul", "sofia", "tim")
        val open = SchoolClass("9b", "9b", studentIds = persistentListOf("anna", "emre", "jonas", "lena", "mia", "paul"))
        val classes = listOf(
            SchoolClass("8b", "8b · 2025/26", archived = true, studentIds = persistentListOf("emre", "mia")),
            SchoolClass("9a", "9a", studentIds = persistentListOf("clara", "david", "ella", "finn", "hannah", "luca", "sofia")),
            open,
            SchoolClass("club", "Spanish club", studentIds = persistentListOf("anna", "clara", "lena", "sofia", "tim")),
        )
        val canvasStudents = ids.map { withClasses(Student(it, it.replaceFirstChar(Char::uppercase)), classes) }.toImmutableList()
        val canvasSummaries = classes.map { ClassSummary(it, persistentListOf(), evaluationCount = 0) }.toImmutableList()
        val draft = AddStudentsDraft(filterClassId = "club", pickedIds = persistentSetOf("sofia", "tim"))

        val picker = OtherClassesPickerBuilder.of(open, canvasStudents, canvasSummaries, draft)

        assertEquals(listOf(null, "9a", "club", "8b"), picker.filters.map { it.classId })
        assertEquals(listOf(8, 7, 3, 0), picker.filters.map { it.count })
        assertEquals(listOf("clara", "sofia", "tim"), picker.candidates.map { it.studentId })
        assertEquals(SelectAllItem("Spanish club", count = 3, isChecked = false), picker.selectAll)
        assertEquals(2, picker.selectedCount)
        assertEquals(6, picker.hiddenMemberCount)
    }
}
