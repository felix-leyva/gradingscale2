package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.PASTE
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.classA
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.m2
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.o1
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.o2
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.o3
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.o4
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.o5
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.schoolClass
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.spanishClub
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.student
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.students
import de.felixlf.gradingscale2.entities.rubric.ClassesMatcherFixture.studentsNamed
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StudentNameMatcherTest {

    private fun match(differentPersonRows: ImmutableSet<Int> = persistentSetOf(), text: String = PASTE) =
        StudentNameMatcher.matchPaste(text, schoolClass, students, differentPersonRows)

    private val noOverrideRows = listOf(
        PastedName.Existing(0, "sofia wolf", o1),
        PastedName.Skipped(1, "JONAS WEBER"),
        PastedName.Existing(2, "Tim Krüger", o2),
        PastedName.Existing(3, "Tim Krüger", o3),
        PastedName.New(4, "Tim Krüger", hasSameNameStudent = false),
        PastedName.New(5, "Nina", hasSameNameStudent = false),
        PastedName.New(6, "Nina", hasSameNameStudent = false),
        PastedName.New(7, "Becker, Anna", hasSameNameStudent = false),
        PastedName.Skipped(8, "anna becker"),
        PastedName.Existing(9, "lena", o4),
    )

    @Test
    fun paste_rows_new_existing_skipped_with_exact_counts() {
        val result = match()

        assertEquals(noOverrideRows, result.rows)
        assertEquals(10, result.nameCount)
        assertEquals(4, result.newCount)
        assertEquals(4, result.existingCount)
        assertEquals(2, result.skippedCount)
        assertEquals(8, result.addCount)
        assertEquals(listOf("Tim Krüger", "Nina", "Nina", "Becker, Anna"), result.newNames)
        assertEquals(listOf("o1", "o2", "o3", "o4"), result.existingStudentIds)
    }

    @Test
    fun each_stored_student_matched_at_most_once() {
        val result = StudentNameMatcher.matchPaste("Tim Krüger\nTim Krüger\nTim Krüger", schoolClass, students, persistentSetOf())

        assertEquals(
            listOf(
                PastedName.Existing(0, "Tim Krüger", o2),
                PastedName.Existing(1, "Tim Krüger", o3),
                PastedName.New(2, "Tim Krüger", hasSameNameStudent = false),
            ),
            result.rows,
        )
    }

    @Test
    fun namesake_ties_follow_input_order_then_name_order() {
        val laterIdFirst = persistentListOf(o3, o2)
        val tied = StudentNameMatcher.matchPaste("Tim Krüger\nTim Krüger\nTim Krüger", schoolClass, laterIdFirst, persistentSetOf())
        assertEquals(listOf("o3", "o2"), tied.existingStudentIds)
        assertEquals(PastedName.New(2, "Tim Krüger", hasSameNameStudent = false), tied.rows[2])

        val lowerFirst = student("t1", "tim krüger")
        val upper = student("t2", "Tim Krüger")
        val caseOnly = StudentNameMatcher.matchPaste("TIM KRÜGER", schoolClass, persistentListOf(lowerFirst, upper), persistentSetOf())
        assertEquals(listOf<PastedName>(PastedName.Existing(0, "TIM KRÜGER", upper)), caseOnly.rows)
    }

    @Test
    fun duplicates_are_kept_as_separate_new_rows() {
        val result = StudentNameMatcher.matchPaste("Nina\nNina", schoolClass, students, persistentSetOf())

        assertEquals(listOf<PastedName>(PastedName.New(0, "Nina", false), PastedName.New(1, "Nina", false)), result.rows)
        assertEquals(listOf("Nina", "Nina"), result.newNames)
        assertEquals(2, result.addCount)
    }

    @Test
    fun different_person_override_and_back() {
        val overrideTwo = match(persistentSetOf(2))
        assertEquals(PastedName.New(2, "Tim Krüger", hasSameNameStudent = true), overrideTwo.rows[2])
        assertEquals(PastedName.Existing(3, "Tim Krüger", o2), overrideTwo.rows[3])
        assertEquals(PastedName.Existing(4, "Tim Krüger", o3), overrideTwo.rows[4])
        assertEquals(
            listOf(4, 4, 2, 8),
            listOf(overrideTwo.newCount, overrideTwo.existingCount, overrideTwo.skippedCount, overrideTwo.addCount),
        )
        assertEquals(listOf("o1", "o2", "o3", "o4"), overrideTwo.existingStudentIds)
        assertEquals(listOf("Tim Krüger", "Nina", "Nina", "Becker, Anna"), overrideTwo.newNames)

        val overrideTwoAndThree = match(persistentSetOf(2, 3))
        assertEquals(PastedName.New(2, "Tim Krüger", hasSameNameStudent = true), overrideTwoAndThree.rows[2])
        assertEquals(PastedName.New(3, "Tim Krüger", hasSameNameStudent = true), overrideTwoAndThree.rows[3])
        assertEquals(PastedName.Existing(4, "Tim Krüger", o2), overrideTwoAndThree.rows[4])
        assertEquals(
            listOf(5, 3, 2, 8),
            listOf(
                overrideTwoAndThree.newCount,
                overrideTwoAndThree.existingCount,
                overrideTwoAndThree.skippedCount,
                overrideTwoAndThree.addCount,
            ),
        )

        // "Same person" again = the index leaves the set.
        assertEquals(noOverrideRows, match(persistentSetOf()).rows)
        assertEquals(noOverrideRows, match(persistentSetOf(1)).rows, "a Skipped row cannot be overridden")
        assertEquals(noOverrideRows, match(persistentSetOf(99)).rows, "out of range")
    }

    @Test
    fun override_on_a_row_without_free_namesake_offers_no_same_person() {
        val result = match(persistentSetOf(4, 5))

        assertEquals(PastedName.New(4, "Tim Krüger", hasSameNameStudent = false), result.rows[4])
        assertEquals(PastedName.New(5, "Nina", hasSameNameStudent = false), result.rows[5])
        assertEquals(listOf("o1", "o2", "o3", "o4"), result.existingStudentIds)
    }

    @Test
    fun member_name_wins_over_free_namesake() {
        val result = StudentNameMatcher.matchPaste("anna becker", schoolClass, students, persistentSetOf())

        assertEquals(listOf<PastedName>(PastedName.Skipped(0, "anna becker")), result.rows)
        assertEquals(0, result.addCount)
    }

    @Test
    fun blank_and_whitespace_paste() {
        listOf("", "\n \r\n").forEach { text ->
            val result = match(text = text)
            assertTrue(result.rows.isEmpty())
            assertEquals(0, result.nameCount)
            assertEquals(0, result.addCount)
        }
        val endings = match(text = "\rA\r\nB\n")
        assertEquals(listOf<PastedName>(PastedName.New(0, "A", false), PastedName.New(1, "B", false)), endings.rows)
    }

    @Test
    fun existing_row_carries_classes() {
        val existing = match().rows[0] as PastedName.Existing

        assertEquals(listOf(classA, spanishClub), existing.student.otherActiveClasses(schoolClass.id))
    }

    @Test
    fun suggestions_contains_case_insensitive_max_four_not_in_class() {
        val unsorted = studentsNamed("Zoe", "Leon", "Eva", "Lea", "Emre", "Ben", "Elena")
        val classWithElena = SchoolClass("class-x", "X", studentIds = persistentListOf("s6"))

        assertEquals(
            listOf("Ben", "Emre", "Eva", "Lea"),
            StudentNameMatcher.suggestions(" E ", classWithElena, unsorted).map { it.student.name },
        )
        assertEquals(listOf(o2, o3), StudentNameMatcher.suggestions("tim", schoolClass, students))
        assertEquals(listOf(o5), StudentNameMatcher.suggestions("BECK", schoolClass, students), "the member Anna is excluded")
        assertTrue(StudentNameMatcher.suggestions("  ", schoolClass, students).isEmpty())
        assertTrue(StudentNameMatcher.suggestions("jonas", schoolClass, students).isEmpty(), "only the member matches")
        assertEquals(listOf(o5, o4, o1), StudentNameMatcher.suggestions("a", schoolClass, students), "fewer than four")
    }

    @Test
    fun enter_rule() {
        assertEquals(QuickAddAction.Blank, StudentNameMatcher.enterAction("   ", schoolClass, students))
        assertEquals(QuickAddAction.AlreadyInClass(m2.student), StudentNameMatcher.enterAction(" anna BECKER ", schoolClass, students))
        assertEquals(QuickAddAction.AddExisting(o2), StudentNameMatcher.enterAction("tim krüger", schoolClass, students))
        assertEquals(QuickAddAction.AddExisting(o3), StudentNameMatcher.enterAction("tim krüger", schoolClass, persistentListOf(o3, o2)))
        assertEquals(QuickAddAction.AddNew("Nina"), StudentNameMatcher.enterAction("Nina ", schoolClass, students))
        assertEquals(QuickAddAction.AddNew("So"), StudentNameMatcher.enterAction("So", schoolClass, students))
    }
}
