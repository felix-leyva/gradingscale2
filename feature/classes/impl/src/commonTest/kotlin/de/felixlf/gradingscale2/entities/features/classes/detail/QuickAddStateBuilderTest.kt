package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.nineB
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.students
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.withMembers
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuickAddStateBuilderTest {
    private val sofiaAdams = Student("adams", "Sofia Adams")
    private val extra =
        listOf(
            sofiaAdams,
            Student("sonja", "Sonja Berg"),
            Student("sorge", "Jasmin Sorge"),
            Student("sophie", "Sophie Kim"),
            Student("sommer", "Tom Sommer"),
        )

    /** 9b with Sofia Adams as a member, so the first "So" match is a member and must not be suggested. */
    private val nineBWithAdams = nineB.withMembers("jonas", "mia", "adams")
    private val classes = listOf(ClassesTestFixtures.archived8b, nineBWithAdams, ClassesTestFixtures.club)
    private val allStudents = students(*extra.toTypedArray(), classes = classes)

    @Test
    fun quickAdd_hints_blank_idle() {
        val state = QuickAddStateBuilder.of("   ", nineBWithAdams, allStudents)

        assertEquals(QuickAddHint.Idle, state.hint)
        assertTrue(state.suggestions.isEmpty())
        assertFalse(state.showsSuggestions)
    }

    @Test
    fun quickAdd_hints_suggestions_atMostFourNonMembers_aToZ() {
        val state = QuickAddStateBuilder.of("So", nineBWithAdams, allStudents)

        assertEquals(listOf("Jasmin Sorge", "Sofia Wolf", "Sonja Berg", "Sophie Kim"), state.suggestions.map { it.name })
        assertEquals(QuickAddHint.AddsNew, state.hint)
        assertTrue(state.showsSuggestions)
    }

    @Test
    fun quickAdd_hints_exactMemberOtherCase_alreadyInClass() {
        val state = QuickAddStateBuilder.of("JONAS WEBER", nineBWithAdams, allStudents)

        assertEquals(QuickAddHint.AlreadyInClass("9b"), state.hint)
        assertTrue(state.isNewRowBlocked)
    }

    @Test
    fun quickAdd_hints_exactNonMember_addsExisting() {
        val state = QuickAddStateBuilder.of(" sofia wolf ", nineBWithAdams, allStudents)

        assertEquals(QuickAddHint.AddsExisting("Sofia Wolf"), state.hint)
        assertFalse(state.isNewRowBlocked)
    }

    @Test
    fun quickAdd_suggestion_classesText_activeOtherClassesOnly() {
        val state = QuickAddStateBuilder.of("o", nineBWithAdams, allStudents)

        assertEquals("Spanish club", state.suggestions.first { it.studentId == "sofia" }.classesText)
        assertNull(state.suggestions.first { it.studentId == "lena" }.classesText)
    }
}
