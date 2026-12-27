package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationCommand
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The name typed in "Evaluation details" lives as long as the open form: not shorter (window change), not longer. */
@OptIn(ExperimentalTestApi::class)
class EvaluationOverlaysTest {
    private var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
    private var isAppRunning by mutableStateOf(true)
    private var overlay by mutableStateOf<EvaluationOverlay?>(EvaluationOverlay.Details)
    private var layout by mutableStateOf(CriteriaTreeLayout.Phone)
    private val commands = mutableListOf<EvaluationCommand>()

    @Test
    fun `The typed name survives a wider window and is the one saved`() = keepsTypedName(
        CriteriaTreeLayout.Phone,
        CriteriaTreeLayout.Desktop,
    )

    @Test
    fun `The typed name survives a narrower window and is the one saved`() =
        keepsTypedName(CriteriaTreeLayout.Desktop, CriteriaTreeLayout.Phone)

    @Test
    fun `A cancelled name is gone when the form opens again`() = runOverlays {
        nameField().performTextReplacement(TYPED)
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(null, overlay)

        overlay = EvaluationOverlay.Details
        waitForIdle()

        nameField().assertTextContains(STORED)
    }

    /** The open form is not restored after the app was ended, so its text must not come back in a later one. */
    @Test
    fun `A name typed before the app was ended does not replace the stored one`() = runOverlays {
        nameField().performTextReplacement(TYPED)
        waitForIdle()

        val saved = registry.performSave()
        isAppRunning = false
        waitForIdle()
        overlay = null
        registry = SaveableStateRegistry(saved) { true }
        isAppRunning = true
        waitForIdle()
        overlay = EvaluationOverlay.Details
        waitForIdle()

        nameField().assertTextContains(STORED)
    }

    @Test
    fun `Edit class shows the window it was given for the class of the evaluation`() {
        overlay = EvaluationOverlay.EditClass
        runOverlays {
            onNodeWithText("Window of class ${EvaluationPreviewData.evaluation().classId}").performClick()
            waitForIdle()
            assertEquals(null, overlay)
            assertEquals(emptyList(), commands)
        }
    }

    @Test
    fun `Export shows the window it was given for this evaluation`() {
        overlay = EvaluationOverlay.Export
        runOverlays {
            onNodeWithText("Export of ${EvaluationPreviewData.evaluation().evaluationId}").performClick()
            waitForIdle()
            assertEquals(null, overlay)
            assertEquals(emptyList(), commands)
        }
    }

    private fun keepsTypedName(before: CriteriaTreeLayout, after: CriteriaTreeLayout) {
        layout = before
        runOverlays {
            nameField().assertTextContains(STORED)
            nameField().performTextReplacement(TYPED)

            layout = after
            waitForIdle()

            nameField().assertTextContains(TYPED)
            onNodeWithText("Save").performClick()
            waitForIdle()
            assertEquals(listOf<EvaluationCommand>(EvaluationCommand.Rename(TYPED)), commands)
        }
    }

    private fun ComposeUiTest.nameField() = onNode(hasSetTextAction())

    private fun runOverlays(block: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            if (isAppRunning) {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    AppTheme {
                        EvaluationOverlays(
                            overlay = overlay,
                            uiState = EvaluationPreviewData.evaluation(name = STORED),
                            layout = layout,
                            onCommand = { commands += it },
                            onOverlayChange = { overlay = it },
                            editClassWindow = { classId, onDismiss ->
                                TextButton(onClick = onDismiss) { Text("Window of class $classId") }
                            },
                            exportWindow = { evaluationId, onDismiss ->
                                TextButton(onClick = onDismiss) { Text("Export of $evaluationId") }
                            },
                        )
                    }
                }
            }
        }
        waitForIdle()
        block()
    }

    private companion object {
        const val STORED = "Spanish oral exam"
        const val TYPED = "Typed name"
    }
}
