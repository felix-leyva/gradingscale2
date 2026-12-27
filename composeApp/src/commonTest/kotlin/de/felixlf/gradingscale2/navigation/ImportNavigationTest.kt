package de.felixlf.gradingscale2.navigation

import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImportPlace
import kotlin.test.Test
import kotlin.test.assertEquals

class ImportNavigationTest {
    private val rubricsList = AppNavState.Start.copy(tab = Destinations.RubricsAndClasses, part = RubricPart.Rubrics)
    private val spain = ImportPlace(ImportPart.GradeScales, "ES")

    private fun after(before: AppNavState, change: AppNavController.() -> Unit): AppNavState =
        AppNavControllerImpl(before).apply(change).state

    @Test
    fun fromTheRubrics_importOpensOnRubrics_andKeepsTheCountry() {
        val after = after(rubricsList.copy(importPlace = spain)) { openImport(ImportPart.Rubrics) }

        assertEquals(Destinations.GradeImporter, after.tab)
        assertEquals(ImportPlace(ImportPart.Rubrics, "ES"), after.importPlace)
        assertEquals(RubricPart.Rubrics, after.part)
    }

    @Test
    fun aLateTap_whileAnotherTabIsLit_changesNothing() {
        val grades = AppNavState.Start

        assertEquals(grades, after(grades) { openImport(ImportPart.Rubrics) })
        assertEquals(grades, after(grades) { changeImport(spain) })
    }

    @Test
    fun leavingImport_keepsPartAndCountry_andBackGoesToTheGradesList() {
        val controller = AppNavControllerImpl(AppNavState.Start.copy(tab = Destinations.GradeImporter))

        controller.changeImport(spain)
        controller.back()
        assertEquals(Destinations.GradeScaleList, controller.state.tab)
        controller.selectTab(Destinations.GradeImporter)

        assertEquals(spain, controller.state.importPlace)
    }
}
