package de.felixlf.gradingscale2.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class FindSharedPathTest {
    @Test
    fun findShared_opensImportOnRubrics() {
        val probes = ProbeScreens()
        val app = NavTestApp(listOf(probes.module))

        app.run {
            with(app) {
                navigate { selectTab(Destinations.RubricsAndClasses) }
                navigate { selectPart(RubricPart.Rubrics) }

                runOnIdle { probes.call("onFindShared") }
                waitForIdle()

                assertEquals(Destinations.GradeImporter, controller.state.tab)
                assertEquals(ImportPart.Rubrics, controller.state.importPlace.part)
                assertEquals(ProbeScreens.IMPORTER, probes.shown.name)
            }
        }
    }

    @Test
    fun withoutSharing_theRubricListHasNoWayToIt() {
        val probes = ProbeScreens(isSharingAvailable = false)
        val app = NavTestApp(listOf(probes.module))

        app.run {
            with(app) {
                navigate { selectTab(Destinations.RubricsAndClasses) }
                navigate { selectPart(RubricPart.Rubrics) }

                assertFalse(probes.offers("onFindShared"))
            }
        }
    }
}
