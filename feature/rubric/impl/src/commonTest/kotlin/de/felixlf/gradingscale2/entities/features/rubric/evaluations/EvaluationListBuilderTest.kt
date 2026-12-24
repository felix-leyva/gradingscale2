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
        rubricName: String? = "Oral exam",
    ) = EvaluationProgress(
        evaluation = Evaluation(id, "r1", name, classId, className, roster.take(students).map(::RosterStudent).toPersistentList()),
        rubricName = rubricName,
        isClassArchived = isArchived,
        studentCount = students,
        doneCount = done,
        hasGrades = hasGrades,
        nextStudentId = next,
    )

    private fun build(vararg progress: EvaluationProgress, filter: EvaluationFilter = EvaluationFilter.All) =
        EvaluationListBuilder.build(persistentListOf(*progress), filter, hasUsableRubric = true)

    private fun filterShowing(new: List<EvaluationProgress>, vararg progress: EvaluationProgress, chosen: EvaluationFilter) =
        EvaluationListBuilder.filterShowing(new, persistentListOf(*progress), chosen)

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
            EvaluationListItem(
                id = "e",
                name = "Term 1 oral",
                className = "9b",
                rubricName = "Oral exam",
                group = EvaluationGroup.InProgress,
                studentCount = 3,
                doneCount = 1,
                nextStudent = NextStudent("s2", "Anna"),
            ),
            item,
        )
        assertFalse(item.isNameMissing)
        assertTrue(item.copy(name = " ").isNameMissing)
        assertNull(build(progress("e", done = 3, next = null)).sections.single().items.single().nextStudent)
    }

    /** The rubric tells two evaluations with the same name and class apart. */
    @Test
    fun items_haveTheNameOfTheirOwnRubric() {
        val state =
            build(progress("1"), progress("2", rubricName = "Essay"), progress("3", rubricName = ""), progress("4", rubricName = null))
        assertEquals(listOf(null, "", "Essay", "Oral exam"), state.sections.single().items.map { it.rubricName })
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
    }

    @Test
    fun needsRubricFirst_onlyInAnEmptyListWithoutAUsableRubric() {
        fun state(hasUsableRubric: Boolean, vararg progress: EvaluationProgress) =
            EvaluationListBuilder.build(persistentListOf(*progress), EvaluationFilter.All, hasUsableRubric)
        assertTrue(state(hasUsableRubric = false).needsRubricFirst)
        assertFalse(state(hasUsableRubric = true).needsRubricFirst)
        assertFalse(state(hasUsableRubric = false, progress("1")).needsRubricFirst)
        assertFalse(state(hasUsableRubric = false, progress("1", isArchived = true)).needsRubricFirst)
        assertFalse(EvaluationListUIState.Loading.needsRubricFirst)
    }

    @Test
    fun classFilter_showsThatClassOnly() {
        val state = build(progress("1", "9a"), progress("2", "9b"), progress("3", "9a"), filter = EvaluationFilter.OfClass("class-9a"))
        assertEquals(mapOf(EvaluationGroup.NotStarted to listOf("3", "1")), state.ids())
        assertEquals(EvaluationFilter.OfClass("class-9a"), state.selected())
    }

    @Test
    fun filterShowing_keepsAFilterWithEvaluations_elseAll() {
        val of9b = EvaluationFilter.OfClass("class-9b")
        val other = progress("1", "9a")
        assertEquals(of9b, filterShowing(emptyList(), other, progress("2", "9b"), chosen = of9b))
        assertEquals(EvaluationFilter.All, filterShowing(emptyList(), other, chosen = of9b), "class is gone")
        assertEquals(
            EvaluationFilter.All,
            filterShowing(emptyList(), other, progress("2", "9b", isArchived = true), chosen = of9b),
            "archived",
        )
        assertEquals(EvaluationFilter.All, filterShowing(emptyList(), other, chosen = EvaluationFilter.Archived))
        assertEquals(EvaluationFilter.All, filterShowing(emptyList(), chosen = of9b))
    }

    @Test
    fun filterShowing_changesToTheClassOfANewEvaluationThatItWouldHide() {
        val old = progress("1", "9a")
        val new = progress("2", "9b")
        val of9b = EvaluationFilter.OfClass("class-9b")
        assertEquals(of9b, filterShowing(listOf(new), old, new, chosen = EvaluationFilter.OfClass("class-9a")))
        assertEquals(of9b, filterShowing(listOf(new), old, new, chosen = EvaluationFilter.Archived))
        assertEquals(of9b, filterShowing(listOf(new), old, new, chosen = of9b))
        assertEquals(EvaluationFilter.All, filterShowing(listOf(new), old, new, chosen = EvaluationFilter.All))
        val newArchived = progress("3", "8b", isArchived = true)
        assertEquals(EvaluationFilter.Archived, filterShowing(listOf(newArchived), old, newArchived, chosen = of9b))
    }

    /** One class would hide the other new evaluation. */
    @Test
    fun filterShowing_newEvaluationsOfSeveralClasses_isAll_unlessOneFilterShowsThem() {
        val old = progress("1", "9a")
        val new9a = progress("2", "9a")
        val new9b = progress("3", "9b")
        val alsoNew9b = progress("4", "9b")
        val new9c = progress("5", "9c")
        val of9a = EvaluationFilter.OfClass("class-9a")
        val of9b = EvaluationFilter.OfClass("class-9b")
        assertEquals(EvaluationFilter.All, filterShowing(listOf(new9b, new9c), old, new9b, new9c, chosen = of9a))
        assertEquals(EvaluationFilter.All, filterShowing(listOf(new9a, new9b), old, new9a, new9b, chosen = of9a), "one is hidden")
        assertEquals(EvaluationFilter.All, filterShowing(listOf(new9b, new9a), old, new9b, new9a, chosen = of9a), "the older one is hidden")
        assertEquals(of9b, filterShowing(listOf(new9b, alsoNew9b), old, new9b, alsoNew9b, chosen = of9a))
        assertEquals(of9a, filterShowing(listOf(new9a), old, new9a, chosen = of9a))
    }
}
