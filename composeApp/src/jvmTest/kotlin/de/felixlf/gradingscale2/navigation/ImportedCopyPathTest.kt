package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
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

    /** With an editor open the teacher stays on Import: that editor must not pass for the copy. */
    @Test
    fun withARubricEditorOpen_theImportStays_andOpenShowsTheCopyOnTop() = app.run {
        with(app) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            navigate { open(EditRubricRoute("mine")) }
            navigate { selectTab(Destinations.GradeImporter) }

            call("onImportedRubric", "r7")
            awaitSnackbar()
            assertEquals(ProbeScreens.IMPORTER, probes.shown.name)
            onNodeWithText("Open").performClick()
            waitForIdle()

            assertEquals("${ProbeScreens.EDITOR} r7", probes.shown.name)
            navigate { back() }
            assertEquals("${ProbeScreens.EDITOR} mine", probes.shown.name)
        }
    }

    @Test
    fun openMine_withAnUnfinishedWizard_opensOnTopOfIt() = app.run {
        with(app) {
            navigate { selectTab(Destinations.RubricsAndClasses) }
            navigate { open(CreateRubricRoute) }
            navigate { selectTab(Destinations.GradeImporter) }

            call("onOpenMyRubric", "r7")
            assertEquals("${ProbeScreens.EDITOR} r7", probes.shown.name)
            navigate { back() }

            assertEquals(ProbeScreens.WIZARD, probes.shown.name)
        }
    }

    @Test
    fun open_worksAlsoAfterTheTeacherWentElsewhere() = onImport(ImportPart.Rubrics) {
        call("onImportedRubric", "r7")
        awaitSnackbar()
        with(app) { navigate { selectTab(Destinations.GradeScaleList) } }

        onNodeWithText("Open").performClick()
        waitForIdle()

        assertEquals("${ProbeScreens.EDITOR} r7", probes.shown.name)
    }
}
