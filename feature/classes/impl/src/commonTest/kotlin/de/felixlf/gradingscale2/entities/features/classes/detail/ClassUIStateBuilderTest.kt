package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.details
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.oralExam
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.NameDraft
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassUIStateBuilderTest {
    private val found = ClassStored.Found("9b", details(), students(), summaries())

    @Test
    fun load_mapsDetails_membersAndAlsoIn() {
        val state = ClassUIStateBuilder.of(found, ClassLocalState(classId = "9b"), NameSaveStatus.Saved)

        assertFalse(state.isLoading)
        assertEquals("9b", state.name)
        assertEquals(listOf("jonas", "mia"), state.members.map { it.studentId })
        assertEquals(listOf("JW", "MK"), state.members.map { it.initials })
        // Mia is in archived 8b (listed first), 9b (the open class) and Spanish club: only the club counts.
        assertEquals("Spanish club", state.members.first { it.studentId == "mia" }.alsoInText)
        assertNull(state.members.first { it.studentId == "jonas" }.alsoInText)
        assertTrue(state.isUsed)
        assertFalse(state.canDelete)
    }

    @Test
    fun load_quickAddCarriesTheClearCount() {
        val local = ClassLocalState(classId = "9b", quickQuery = "So", quickQueryClears = 3)

        val state = ClassUIStateBuilder.of(found, local, NameSaveStatus.Saved)

        assertEquals("So", state.quickAdd.query)
        assertEquals(3, state.quickAdd.clearCount)
    }

    @Test
    fun load_mapsDetails_evaluations() {
        val noRubric = oralExam.copy(
            evaluation = oralExam.evaluation.copy(id = "e2", name = "Essay"),
            rubricName = null,
            completedCount = null,
        )
        val stored = found.copy(details = details(evaluations = listOf(oralExam, noRubric)))

        val state = ClassUIStateBuilder.of(stored, ClassLocalState(classId = "9b"), NameSaveStatus.Saved)
        assertEquals(
            listOf(
                ClassEvaluationItem("e1", "Spanish oral exam", "Oral exam, year 9", 4, 0),
                ClassEvaluationItem("e2", "Essay", null, null, 0),
            ),
            state.evaluations.toList(),
        )
    }

    @Test
    fun load_draftNameAndStatusWin() {
        val state = ClassUIStateBuilder.of(found, ClassLocalState(classId = "9b", nameDraft = NameDraft("9b", "")), NameSaveStatus.Pending)

        assertEquals("", state.name)
        assertTrue(state.isNameMissing)
        assertEquals(NameSaveStatus.Pending, state.saveStatus)
    }

    @Test
    fun load_missingClass_isMissing() {
        val state = ClassUIStateBuilder.of(ClassStored.Missing("9b"), ClassLocalState(classId = "9b"), NameSaveStatus.Saved)

        assertTrue(state.isMissing)
        assertFalse(state.isLoading)
    }

    @Test
    fun load_storedOfOtherId_isLoading() {
        assertEquals(ClassUIState.Loading, ClassUIStateBuilder.of(found, ClassLocalState(classId = "9a"), NameSaveStatus.Saved))
        assertEquals(
            ClassUIState.Loading,
            ClassUIStateBuilder.of(ClassStored.Missing("9b"), ClassLocalState(classId = "9a"), NameSaveStatus.Saved),
        )
    }

    @Test
    fun copySelfSource_isOpenClass_evenArchived() {
        val stored = ClassStored.Found(
            "8b",
            details(
                schoolClass = summaries().first {
                    it.schoolClass.id == "8b"
                }.schoolClass,
            ),
            students(),
            summaries(),
        )

        val state = ClassUIStateBuilder.of(stored, ClassLocalState(classId = "8b"), NameSaveStatus.Saved)
        assertEquals("8b", state.copySelfSource?.classId)
        assertTrue(state.copySelfSource?.isArchived == true)
    }

    @Test
    fun builder_addStudents_closedNull_openBuiltWithDraftNameAndMemberCount() {
        assertNull(ClassUIStateBuilder.of(found, ClassLocalState(classId = "9b"), NameSaveStatus.Saved).addStudents)

        val open =
            ClassLocalState(
                classId = "9b",
                nameDraft = NameDraft("9b", "9bx"),
                addStudents = AddStudentsDraft(isOpen = true, pasteText = "Sofia Wolf"),
            )
        val state = ClassUIStateBuilder.of(found, open, NameSaveStatus.Saved).addStudents
        assertEquals("9bx", state?.className)
        assertEquals(2, state?.memberCount)
        assertEquals(1, state?.paste?.existingCount)
    }

    @Test
    fun builder_addStudents_previousIdStored_loadingWithoutWindow() {
        val open = ClassLocalState(classId = "club", addStudents = AddStudentsDraft(isOpen = true))
        val state = ClassUIStateBuilder.of(found, open, NameSaveStatus.Saved)
        assertTrue(state.isLoading)
        assertNull(state.addStudents)
    }
}
