package de.felixlf.gradingscale2.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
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
}
