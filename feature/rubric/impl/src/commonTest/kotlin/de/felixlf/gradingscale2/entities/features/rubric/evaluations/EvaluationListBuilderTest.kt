package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.students.NextStudent
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluationListBuilderTest {
    private val roster = listOf(Student("s1", "Paul"), Student("s2", "Anna"), Student("s3", "Mia"))

    private fun progress(
        id: String,
        className: String = "9b",
        classId: String = "class-$className",
        name: String = "Term 1 oral",
        students: Int = 3,
        done: Int? = 0,
        hasGrades: Boolean = (done ?: 0) > 0,
        next: String? = "s2",
        isArchived: Boolean = false,
    ) = EvaluationProgress(
        evaluation = Evaluation(id, "r1", name, classId, className, roster.take(students).map(::RosterStudent).toPersistentList()),
        rubricName = "Oral exam",
        isClassArchived = isArchived,
        studentCount = students,
        doneCount = done,
        hasGrades = hasGrades,
        nextStudentId = next,
    )

    private fun build(vararg progress: EvaluationProgress, filter: EvaluationFilter = EvaluationFilter.All) =
        EvaluationListBuilder.build("Oral exam", persistentListOf(*progress), filter)

    private fun EvaluationListUIState.ids() = sections.associate { section -> section.group to section.items.map { it.id } }

    private fun EvaluationListUIState.selected() = filterOptions.single { it.isSelected }.filter

    @Test
    fun groups_followTheirLimits() {
        val state = build(
            progress("done", done = 3, next = null),
            progress("one-done", done = 1),
            progress("nothing", done = 0),
            progress("first-grade-nobody-done", done = 0, hasGrades = true),
            progress("no-students", students = 0, done = 0, next = null),
        )
        assertEquals(
            mapOf(
                EvaluationGroup.InProgress to listOf("first-grade-nobody-done", "one-done"),
                EvaluationGroup.NotStarted to listOf("no-students", "nothing"),
                EvaluationGroup.Done to listOf("done"),
            ),
            state.ids(),
        )
        assertEquals(EvaluationGroup.entries.toList(), state.sections.map { it.group }, "in this order on the screen")
    }

    @Test
    fun oneStudent_doneIsDone() {
        assertEquals(mapOf(EvaluationGroup.Done to listOf("e")), build(progress("e", students = 1, done = 1, next = null)).ids())
    }

    @Test
    fun newestFirst_insideAGroup_alsoWithTheSameName() {
        val state = build(progress("old", name = "A"), progress("middle", name = "C"), progress("new", name = "A"))
        assertEquals(mapOf(EvaluationGroup.NotStarted to listOf("new", "middle", "old")), state.ids())
    }

    /** Part 5 names the first student there, but grading could only say that the rubric or scale is gone. */
    @Test
    fun unknownProgress_isNeverDone_andHasNoNextStudent() {
        val state = build(
            progress("graded", done = null, hasGrades = true, next = "s1"),
            progress("ungraded", done = null, next = "s1"),
            progress("empty", students = 0, done = null, next = null),
        )
        assertEquals(
            mapOf(EvaluationGroup.InProgress to listOf("graded"), EvaluationGroup.NotStarted to listOf("empty", "ungraded")),
            state.ids(),
        )
        state.sections.flatMap { it.items }.forEach {
            assertNull(it.nextStudent)
            assertNull(it.doneCount)
        }
    }

    @Test
    fun item_hasAllItsValues_andTheNextStudentIsNotTheFirstOfTheRoster() {
        val item = build(progress("e", done = 1)).sections.single().items.single()
        assertEquals(
            EvaluationListItem("e", "Term 1 oral", "9b", EvaluationGroup.InProgress, 3, 1, NextStudent("s2", "Anna")),
            item,
        )
        assertFalse(item.isNameMissing)
        assertTrue(item.copy(name = " ").isNameMissing)
        assertNull(build(progress("e", done = 3, next = null)).sections.single().items.single().nextStudent)
    }

    @Test
    fun filterOptions_areAllThenTheClassesAtoZ_withoutArchivedOnes() {
        val state = build(
            progress("1", className = "10a"),
            progress("2", className = "Old", isArchived = true),
            progress("3", className = "9b"),
            progress("4", className = "9b"),
            progress("5", className = "9b", classId = "other-9b"),
            progress("6", className = "9a"),
        )
        assertEquals(
            listOf(
                EvaluationFilterOption(EvaluationFilter.All, isSelected = true),
                EvaluationFilterOption(EvaluationFilter.OfClass("class-9a"), "9a"),
                EvaluationFilterOption(EvaluationFilter.OfClass("class-9b"), "9b"),
                EvaluationFilterOption(EvaluationFilter.OfClass("other-9b"), "9b"),
                EvaluationFilterOption(EvaluationFilter.OfClass("class-10a"), "10a"),
                EvaluationFilterOption(EvaluationFilter.Archived),
            ),
            state.filterOptions,
        )
        assertEquals(state.filterOptions.size, state.filterOptions.map { it.key }.toSet().size, "two classes with one name")
    }

    @Test
    fun archived_isNotUnderAll_andOnlyBehindItsButton() {
        val active = progress("active")
        val archived = progress("archived", className = "8b", done = 3, next = null, isArchived = true)
        assertEquals(mapOf(EvaluationGroup.NotStarted to listOf("active")), build(archived, active).ids())
        assertEquals(mapOf(EvaluationGroup.Done to listOf("archived")), build(active, archived, filter = EvaluationFilter.Archived).ids())
        assertFalse(build(active).filterOptions.any { it.filter == EvaluationFilter.Archived }, "no button without any")
    }

    @Test
    fun onlyArchived_isNotEmpty_andKeepsTheButton() {
        val state = build(progress("archived", isArchived = true))
        assertTrue(state.sections.isEmpty())
        assertFalse(state.isEmpty)
        assertEquals(listOf(EvaluationFilter.All, EvaluationFilter.Archived), state.filterOptions.map { it.filter })
        assertEquals(EvaluationFilter.All, state.selected())
    }

    @Test
    fun noEvaluations_isEmpty() {
        val state = build(filter = EvaluationFilter.OfClass("class-9b"))
        assertTrue(state.isEmpty)
        assertTrue(state.filterOptions.isEmpty())
        assertFalse(EvaluationListUIState.Loading.isEmpty)
        assertFalse(EvaluationListUIState(isLoading = false, isMissing = true).isEmpty)
    }

    @Test
    fun classFilter_showsThatClassOnly() {
        val state = build(progress("1", "9a"), progress("2", "9b"), progress("3", "9a"), filter = EvaluationFilter.OfClass("class-9a"))
        assertEquals(mapOf(EvaluationGroup.NotStarted to listOf("3", "1")), state.ids())
        assertEquals(EvaluationFilter.OfClass("class-9a"), state.selected())
    }

    @Test
    fun filterWithoutEvaluations_isAll() {
        val other = progress("1", "9a")
        val archivedClass = progress("2", "9b", isArchived = true)
        assertEquals(EvaluationFilter.All, build(other, filter = EvaluationFilter.OfClass("class-9b")).selected(), "class is gone")
        assertEquals(
            EvaluationFilter.All,
            build(other, archivedClass, filter = EvaluationFilter.OfClass("class-9b")).selected(),
            "archived",
        )
        assertEquals(EvaluationFilter.All, build(other, filter = EvaluationFilter.Archived).selected())
        assertEquals(listOf("1"), build(other, filter = EvaluationFilter.Archived).sections.single().items.map { it.id })
    }
}
