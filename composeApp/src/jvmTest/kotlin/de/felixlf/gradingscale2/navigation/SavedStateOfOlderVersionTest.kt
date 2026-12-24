package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigation3.runtime.rememberNavBackStack
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertIsNot

/** Android restores what an older version saved, under the same key when the code around it did not move. */
@OptIn(ExperimentalTestApi::class)
class SavedStateOfOlderVersionTest {
    private val probes = ProbeScreens()
    private val app = NavTestApp(listOf(probes.module))

    @Test
    fun `The back stack of the older version opens Grades List`() {
        val oldValue = savedBackStackOfTheOldVersion()
        assertIsNot<String>(oldValue)

        app.run {
            openEvaluation()
            reopenWith(oldValue)
            assertStartState()
        }
    }

    @Test
    fun `Broken text opens Grades List and own text the same place`() = app.run {
        openEvaluation()
        reopenWith("{broken")
        assertStartState()

        openEvaluation()
        with(app) { endProcessAndReopen() }
        assertEquals("Evaluation e1", probes.shown.name)
    }

    /** Text, but of part 3 to 8 of #68: Rubrics and Classes were main tabs. */
    @Test
    fun `The text of an older version opens Grades List`() = app.run {
        openEvaluation()
        reopenWith("""{"tab":"Rubrics","rubrics":[],"classes":[]}""")
        assertStartState()
    }

    private fun ComposeUiTest.openEvaluation() = with(app) {
        navigate {
            selectTab(Destinations.RubricsAndClasses)
            open(EvaluationRoute("e1"))
        }
    }

    private fun assertStartState() {
        assertEquals(AppNavState.Start, app.controller.state)
        assertEquals(ProbeScreens.GRADES_LIST, probes.shown.name)
    }

    /** Puts [value] where the app stored its own text. */
    private fun ComposeUiTest.reopenWith(value: Any?) = with(app) {
        val ownText = AppNavStateCodec.encode(controller.state)
        endProcessAndReopen { saved ->
            val key = saved.entries.single { (_, values) -> values == listOf(ownText) }.key
            assertIs<String>(saved.getValue(key).single())
            saved + (key to listOf(value))
        }
    }

    private fun savedBackStackOfTheOldVersion(): Any? {
        val registry = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
        var saved: Map<String, List<Any?>> = emptyMap()
        runDesktopComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    rememberNavBackStack(
                        navSavedStateConfiguration,
                        Destinations.GradeScaleList,
                        Destinations.GradeImporter,
                        EvaluationRoute("e1"),
                    )
                }
            }
            waitForIdle()
            saved = registry.performSave()
        }
        return saved.values.single().single()
    }
}
