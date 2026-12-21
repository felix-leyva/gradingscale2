package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.archived8b
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.club
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summary
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassesUIStateBuilderTest {
    private val classes = summaries()

    @Test
    fun builder_splitsActiveAndArchived_keepsUseCaseOrder() {
        // The archived 8b comes first in the use-case order and must still land under Archived.
        val state = ClassesUIStateBuilder.of(classes, students(), ClassesLocalState())

        assertFalse(state.isLoading)
        assertEquals(listOf("9b", "club"), state.activeClasses.map { it.classId })
        assertEquals(listOf("8b"), state.archivedClasses.map { it.classId })
        assertEquals(2, state.activeClassCount)
        assertEquals(1, state.archivedCount)
        assertTrue(state.hasArchived)
    }

    @Test
    fun builder_splitsActiveAndArchived_cardContents() {
        val empty = SchoolClass("7c", "7c")
        val state = ClassesUIStateBuilder.of(classes + summary(empty), students(), ClassesLocalState())

        val nineBCard = state.activeClasses.first { it.classId == "9b" }
        assertEquals("Jonas Weber, Mia Koch", nineBCard.namesPreview)
        assertEquals(2, nineBCard.studentCount)
        assertEquals(1, nineBCard.evaluationCount)
        assertEquals("", state.activeClasses.first { it.classId == "7c" }.namesPreview)
    }

    @Test
    fun builder_studentCount_includesStudentsInNoClass() {
        // Lena is in no class and still counts.
        assertEquals(4, ClassesUIStateBuilder.of(classes, students(), ClassesLocalState()).studentCount)
    }

    @Test
    fun builder_noClasses() {
        val state = ClassesUIStateBuilder.of(emptyList(), students(classes = emptyList()), ClassesLocalState())

        assertTrue(state.hasNoClasses)
        assertEquals(ClassesSelection.AllStudents, state.selection)
    }

    @Test
    fun builder_resolvesSelection_requestedArchivedClassKept() {
        val requested = ClassesSelection.Class("8b")
        assertEquals(requested, ClassesUIStateBuilder.resolveSelection(requested, classes))
    }

    @Test
    fun builder_resolvesSelection_missingId_firstActive() {
        assertEquals(ClassesSelection.Class("9b"), ClassesUIStateBuilder.resolveSelection(ClassesSelection.Class("gone"), classes))
    }

    @Test
    fun builder_resolvesSelection_nullRequest_firstActive() {
        assertEquals(ClassesSelection.Class("9b"), ClassesUIStateBuilder.resolveSelection(null, classes))
    }

    @Test
    fun builder_resolvesSelection_noActiveClass_allStudents() {
        assertEquals(ClassesSelection.AllStudents, ClassesUIStateBuilder.resolveSelection(null, listOf(summary(archived8b))))
    }

    @Test
    fun builder_resolvesSelection_allStudentsKept() {
        assertEquals(ClassesSelection.AllStudents, ClassesUIStateBuilder.resolveSelection(ClassesSelection.AllStudents, classes))
    }

    @Test
    fun builder_nextActive_skipsExcluded_thenAllStudents() {
        assertEquals(ClassesSelection.Class("club"), ClassesUIStateBuilder.nextActive("9b", classes))
        assertEquals(ClassesSelection.AllStudents, ClassesUIStateBuilder.nextActive("9b", listOf(summary(archived8b), summary(nineB))))
        assertEquals(ClassesSelection.Class("9b"), ClassesUIStateBuilder.nextActive("club", listOf(summary(nineB), summary(club))))
    }
}
