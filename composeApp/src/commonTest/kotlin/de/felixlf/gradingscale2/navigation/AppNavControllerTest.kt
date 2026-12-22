package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import kotlin.test.Test
import kotlin.test.assertEquals

class AppNavControllerTest {
    private fun controllerOf(vararg keys: NavKey) = AppNavControllerImpl(NavBackStack(*keys))

    @Test
    fun push_pop_replaceTop_popNeverEmptiesTheStack() {
        val sut = controllerOf(Destinations.GradeScaleList)
        sut.pop()
        assertEquals(listOf<NavKey>(Destinations.GradeScaleList), sut.backStack.toList())
    }

    @Test
    fun push_pop_replaceTop_popRemovesOnlyTheTopKey() {
        val sut = controllerOf(Destinations.GradeScaleList, Destinations.Rubrics, CreateRubricRoute)
        sut.pop()
        assertEquals(listOf<NavKey>(Destinations.GradeScaleList, Destinations.Rubrics), sut.backStack.toList())
    }

    @Test
    fun push_pop_replaceTop_replaceTopSwapsOnlyTheTopKey() {
        val sut = controllerOf(Destinations.GradeScaleList, Destinations.Rubrics, CreateRubricRoute)
        sut.replaceTop(EditRubricRoute("r1"))
        assertEquals(listOf(Destinations.GradeScaleList, Destinations.Rubrics, EditRubricRoute("r1")), sut.backStack.toList())
        assertEquals(EditRubricRoute("r1"), sut.current)
    }

    @Test
    fun push_pop_replaceTop_pushLandsAboveTheCurrentTab() {
        val sut = controllerOf(Destinations.GradeScaleList)
        sut.navigateTopLevel(Destinations.Rubrics)
        sut.push(CreateRubricRoute)
        assertEquals(listOf(Destinations.GradeScaleList, Destinations.Rubrics, CreateRubricRoute), sut.backStack.toList())
    }

    @Test
    fun push_pop_replaceTop_tabSwitchDropsThePushedWizard() {
        val sut = controllerOf(Destinations.GradeScaleList, Destinations.Rubrics, CreateRubricRoute)
        sut.navigateTopLevel(Destinations.GradeScaleCalculator)
        assertEquals(listOf<NavKey>(Destinations.GradeScaleList, Destinations.GradeScaleCalculator), sut.backStack.toList())
    }

    /** A double tap in one frame gets past the isResumed guard of the screens. */
    @Test
    fun push_sameTop_addsOnce() {
        val sut = controllerOf(Destinations.GradeScaleList, Destinations.Classes)
        sut.push(ClassRoute("c1"))
        sut.push(ClassRoute("c1"))
        assertEquals(listOf(Destinations.GradeScaleList, Destinations.Classes, ClassRoute("c1")), sut.backStack.toList())
    }

    @Test
    fun push_sameRouteWithOtherIdOrFurtherDown_isAdded() {
        val sut = controllerOf(ClassRoute("c1"))
        sut.push(EvaluationRoute("e1"))
        sut.push(ClassRoute("c1"))
        sut.push(ClassRoute("c2"))
        assertEquals(
            listOf<NavKey>(ClassRoute("c1"), EvaluationRoute("e1"), ClassRoute("c1"), ClassRoute("c2")),
            sut.backStack.toList(),
        )
    }
}
