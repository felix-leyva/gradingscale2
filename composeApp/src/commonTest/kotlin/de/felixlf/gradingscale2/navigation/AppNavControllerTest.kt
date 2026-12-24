package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavControllerTest {
    private val rubricsStack = listOf(
        EditRubricRoute("r1"),
        EvaluationListRoute("r1"),
        EvaluationRoute("e1"),
        GradeStudentRoute("e1", "s1"),
    )

    private fun stateOf(
        tab: Destinations,
        rubrics: List<NavKey> = persistentListOf(),
        classes: List<NavKey> = persistentListOf(),
    ) = AppNavState(tab, rubrics.toPersistentList(), classes.toPersistentList())

    /** Runs [change] on [before] and checks the whole place, so a change of the other stack is never missed. */
    private fun assertChange(before: AppNavState, after: AppNavState, change: AppNavController.() -> Unit) {
        val sut = AppNavControllerImpl(before)
        sut.change()
        assertEquals(after, sut.state)
    }

    @Test
    fun start_isGradesListWithEmptyStacks() {
        assertEquals(stateOf(Destinations.GradeScaleList), AppNavState.Start)
        assertEquals(Destinations.GradeScaleList, AppNavControllerImpl(AppNavState.Start).current)
    }

    @Test
    fun current_isTheTopRouteOfTheLitTabOnly() {
        val classes = listOf(ClassRoute("c1"))
        assertEquals(rubricsStack.last(), AppNavControllerImpl(stateOf(Destinations.Rubrics, rubricsStack, classes)).current)
        assertEquals(ClassRoute("c1"), AppNavControllerImpl(stateOf(Destinations.Classes, rubricsStack, classes)).current)
        assertEquals(Destinations.Classes, AppNavControllerImpl(stateOf(Destinations.Classes, rubricsStack)).current)
        assertEquals(Destinations.GradeImporter, AppNavControllerImpl(stateOf(Destinations.GradeImporter, rubricsStack, classes)).current)
    }

    @Test
    fun selectTab_neverChangesAStack() = Destinations.entries.forEach { from ->
        Destinations.entries.forEach { to ->
            val before = stateOf(from, rubricsStack, listOf(AllStudentsRoute))
            assertChange(before, before.copy(tab = to)) { selectTab(to) }
        }
    }

    @Test
    fun open_goesOnTopOfTheLitTab() {
        assertChange(
            before = stateOf(Destinations.Rubrics, rubrics = rubricsStack.take(1), classes = listOf(ClassRoute("c1"))),
            after = stateOf(Destinations.Rubrics, rubrics = rubricsStack.take(2), classes = listOf(ClassRoute("c1"))),
        ) { open(EvaluationListRoute("r1")) }
        assertChange(
            before = stateOf(Destinations.Classes, rubrics = rubricsStack),
            after = stateOf(Destinations.Classes, rubrics = rubricsStack, classes = listOf(ClassRoute("c1"))),
        ) { open(ClassRoute("c1")) }
    }

    /** A double tap in one frame gets past the isResumed guard of the screens. */
    @Test
    fun open_sameTop_addsOnce() = assertChange(
        before = stateOf(Destinations.Classes),
        after = stateOf(Destinations.Classes, classes = listOf(ClassRoute("c1"))),
    ) {
        open(ClassRoute("c1"))
        open(ClassRoute("c1"))
    }

    /** No link of the app does this; it only must not get lost or merged. */
    @Test
    fun open_sameRouteFurtherDownOrWithOtherId_isAdded() = assertChange(
        before = stateOf(Destinations.Classes, classes = listOf(ClassRoute("c1"), EvaluationRoute("e1"))),
        after = stateOf(
            Destinations.Classes,
            classes = listOf(ClassRoute("c1"), EvaluationRoute("e1"), ClassRoute("c1"), ClassRoute("c2")),
        ),
    ) {
        open(ClassRoute("c1"))
        open(ClassRoute("c2"))
    }

    /**
     * Every link to a student: "Start grading" of a new evaluation in the list, and an evaluation page that was opened
     * from that list, from a class, or from the wide Classes tab. None of them is above an open student.
     */
    @Test
    fun openGrading_everyPath_endsWithTheEvaluationUnderTheStudent() {
        val list = listOf(EditRubricRoute("r1"), EvaluationListRoute("r1"))
        val evaluation = EvaluationRoute("e1")
        val student = GradeStudentRoute("e1", "s1")
        listOf(
            GradingPath(Destinations.Rubrics, list, list + evaluation + student),
            GradingPath(Destinations.Rubrics, list + evaluation, list + evaluation + student),
            GradingPath(Destinations.Classes, listOf(ClassRoute("c1"), evaluation), listOf(ClassRoute("c1"), evaluation, student)),
            GradingPath(Destinations.Classes, listOf(evaluation), listOf(evaluation, student)),
        ).forEach { (tab, stackBefore, stackAfter) ->
            val other = Destinations.entries.first { it != tab && AppNavState.Start.stackOf(it) != null }
            val otherStack = persistentListOf<NavKey>(EvaluationRoute("e1"))
            fun state(stack: List<NavKey>) = AppNavState.Start.copy(tab = tab)
                .withStack(tab, stack.toPersistentList())
                .withStack(other, otherStack)
            assertChange(state(stackBefore), state(stackAfter)) { openGrading("e1", "s1") }

            val sut = AppNavControllerImpl(state(stackAfter))
            sut.back()
            assertEquals(evaluation, sut.current)
        }
    }

    @Test
    fun openGrading_overAnotherEvaluation_putsItsOwnUnderTheStudent() = assertChange(
        before = stateOf(Destinations.Rubrics, listOf(EvaluationRoute("e1"), EvaluationRoute("e2"))),
        after = stateOf(
            Destinations.Rubrics,
            listOf(EvaluationRoute("e1"), EvaluationRoute("e2"), EvaluationRoute("e1"), GradeStudentRoute("e1", "s1")),
        ),
    ) { openGrading("e1", "s1") }

    /** Two rows tapped in one frame, or one row twice: the first tap wins. */
    @Test
    fun openGrading_secondTapInTheSameFrame_doesNothing() = assertChange(
        before = stateOf(Destinations.Classes, classes = listOf(EvaluationRoute("e1"))),
        after = stateOf(Destinations.Classes, classes = listOf(EvaluationRoute("e1"), GradeStudentRoute("e1", "s1"))),
    ) {
        openGrading("e1", "s1")
        openGrading("e1", "s1")
        openGrading("e1", "s2")
        openGrading("e2", "s1")
    }

    @Test
    fun openGrading_onATabWithoutStack_doesNothing() {
        val state = stateOf(Destinations.GradeScaleCalculator, rubrics = rubricsStack.take(2))
        assertChange(state, state) { openGrading("e1", "s1") }
    }

    /** A second tap in the frame in which the first one already chose the calculator. */
    @Test
    fun open_onATabWithoutStack_doesNothing() {
        listOf(
            Destinations.GradeScaleList,
            Destinations.GradeScaleCalculator,
            Destinations.WeightedGradeCalculator,
            Destinations.GradeImporter,
        ).forEach { tab ->
            val state = stateOf(tab, rubrics = rubricsStack)
            assertChange(state, state) { open(CreateRubricRoute) }
        }
    }

    @Test
    fun back_goesUpOneByOneThenToGradesListAndStaysThere() {
        val sut = AppNavControllerImpl(stateOf(Destinations.Rubrics, rubricsStack))
        val places = List(rubricsStack.size + 2) {
            sut.back()
            sut.current
        }
        assertEquals(
            rubricsStack.dropLast(1).reversed() + Destinations.Rubrics + Destinations.GradeScaleList + Destinations.GradeScaleList,
            places,
        )
    }

    @Test
    fun back_atEveryTab_goesToGradesListAndKeepsTheOtherStack() {
        Destinations.entries.filter { it != Destinations.Rubrics }.forEach { tab ->
            assertChange(stateOf(tab, rubricsStack), stateOf(Destinations.GradeScaleList, rubricsStack)) { back() }
        }
        assertChange(
            before = stateOf(Destinations.Rubrics, classes = listOf(ClassRoute("c1"))),
            after = stateOf(Destinations.GradeScaleList, classes = listOf(ClassRoute("c1"))),
        ) { back() }
    }

    @Test
    fun close_removesOnlyTheNamedRoute_onTopOrCovered() {
        rubricsStack.forEach { route ->
            assertChange(
                before = stateOf(Destinations.Rubrics, rubricsStack),
                after = stateOf(Destinations.Rubrics, rubricsStack - route),
            ) { close(route) }
        }
    }

    @Test
    fun close_reachesAHiddenStackAndLeavesTheLitTab() {
        assertChange(
            before = stateOf(Destinations.GradeScaleCalculator, listOf(CreateRubricRoute), listOf(ClassRoute("c1"))),
            after = stateOf(Destinations.GradeScaleCalculator, classes = listOf(ClassRoute("c1"))),
        ) { close(CreateRubricRoute) }
        assertChange(
            before = stateOf(Destinations.Rubrics, listOf(CreateRubricRoute), listOf(ClassRoute("c1"))),
            after = stateOf(Destinations.Rubrics, listOf(CreateRubricRoute)),
        ) { close(ClassRoute("c1")) }
    }

    /** "Closed" arrives after the user came back: the first answer or the arrow has closed the screen already. */
    @Test
    fun close_goneRoute_doesNothing() {
        assertChange(
            before = stateOf(Destinations.Rubrics, rubricsStack.take(2)),
            after = stateOf(Destinations.Rubrics, rubricsStack.take(1)),
        ) {
            close(EvaluationListRoute("r1"))
            close(EvaluationListRoute("r1"))
        }
        val other = stateOf(Destinations.Classes, rubricsStack, listOf(ClassRoute("c1")))
        assertChange(other, other) { close(ClassRoute("c2")) }
    }

    @Test
    fun close_routeTwiceInTheStack_removesTheUpperOne() = assertChange(
        before = stateOf(Destinations.Classes, classes = listOf(ClassRoute("c1"), EvaluationRoute("e1"), ClassRoute("c1"))),
        after = stateOf(Destinations.Classes, classes = listOf(ClassRoute("c1"), EvaluationRoute("e1"))),
    ) { close(ClassRoute("c1")) }

    @Test
    fun close_routeInBothStacks_removesItFromTheLitTab() {
        val evaluation = listOf(EvaluationRoute("e1"))
        assertChange(
            before = stateOf(Destinations.Classes, evaluation, evaluation),
            after = stateOf(Destinations.Classes, rubrics = evaluation),
        ) { close(EvaluationRoute("e1")) }
    }

    @Test
    fun replace_swapsOnlyTheNamedRoute_onTopCoveredOrHidden() {
        val covered = listOf(EditRubricRoute("r1"), EvaluationListRoute("r1"))
        val swapped = listOf(EditRubricRoute("r2"), EvaluationListRoute("r1"))
        listOf(Destinations.Rubrics, Destinations.Classes, Destinations.GradeScaleList).forEach { tab ->
            assertChange(stateOf(tab, covered), stateOf(tab, swapped)) { replace(EditRubricRoute("r1"), EditRubricRoute("r2")) }
            assertChange(stateOf(tab, listOf(CreateRubricRoute)), stateOf(tab, listOf(EditRubricRoute("r1")))) {
                replace(CreateRubricRoute, EditRubricRoute("r1"))
            }
        }
    }

    @Test
    fun replace_goneRoute_doesNothing() {
        val state = stateOf(Destinations.Rubrics, rubricsStack, listOf(ClassRoute("c1")))
        assertChange(state, state) { replace(CreateRubricRoute, EditRubricRoute("r2")) }
    }

    /** A link to a student: the stack of [tab] when it is tapped, and what it must be then. */
    private data class GradingPath(val tab: Destinations, val stackBefore: List<NavKey>, val stackAfter: List<NavKey>)
}
