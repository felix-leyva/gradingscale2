package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ImportedCopyPathTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))
    private val imported = "Imported. This copy is yours to change."

    /** On Import, having come from Grades List. */
    private fun onImport(part: ImportPart, block: ComposeUiTest.() -> Unit) = app.run {
        with(app) {
            navigate { selectTab(Destinations.GradeImporter) }
            navigate { changeImport(state.importPlace.copy(part = part)) }
            block()
        }
    }

    private fun ComposeUiTest.call(name: String, id: String) {
        runOnIdle { probes.call(name, id) }
        waitForIdle()
    }

    private fun ComposeUiTest.awaitSnackbar() = waitUntil { onAllNodesWithText(imported).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun anImportedRubric_showsTheRubrics_andOpenLeadsToIt() = onImport(ImportPart.Rubrics) {
        call("onImportedRubric", "r7")
        awaitSnackbar()
        assertEquals(ProbeScreens.RUBRICS, probes.shown.name)

        onNodeWithText("Open").performClick()
        waitForIdle()

        assertEquals("${ProbeScreens.EDITOR} r7", probes.shown.name)
    }

    @Test
    fun anImportedScale_isSelectedInGradesList_withNothingToOpen() = onImport(ImportPart.GradeScales) {
        call("onImportedScale", "s7")
        awaitSnackbar()

        assertEquals(ProbeScreens.GRADES_LIST, probes.shown.name)
        assertEquals(listOf("s7"), probes.shownScales)
        assertEquals(0, onAllNodesWithText("Open").fetchSemanticsNodes().size)
    }

    @Test
    fun openMine_leadsToTheRubricOrTheScale() = onImport(ImportPart.Rubrics) {
        call("onOpenMyRubric", "r7")
        assertEquals("${ProbeScreens.EDITOR} r7", probes.shown.name)

        with(app) { navigate { selectTab(Destinations.GradeImporter) } }
        call("onOpenMyScale", "s7")

        assertEquals(ProbeScreens.GRADES_LIST, probes.shown.name)
        assertEquals(listOf("s7"), probes.shownScales)
    }

    /** The editor which was open keeps its unsaved work; the new rubric is in the list behind it. */
    @Test
    fun anOpenRubricEditor_stays() = app.run {
        with(app) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            navigate { open(EditRubricRoute("mine")) }
            navigate { selectTab(Destinations.GradeImporter) }

            call("onImportedRubric", "r7")

            assertEquals("${ProbeScreens.EDITOR} mine", probes.shown.name)
        }
    }
}
