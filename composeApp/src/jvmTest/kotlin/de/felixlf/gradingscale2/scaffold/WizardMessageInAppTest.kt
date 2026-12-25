package de.felixlf.gradingscale2.scaffold

import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.assertWizardStep
import de.felixlf.gradingscale2.navigation.walk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertTrue

/** A message of the wizard is up for 10 seconds between the real bars and rails: longer than a teacher waits for Next. */
@OptIn(ExperimentalTestApi::class)
class WizardMessageInAppTest {
    @Test
    fun `Next and Back work while a message is showing`() = listOf(400 to 900, 900 to 800, 640 to 360).forEach { (width, height) ->
        val world = EvaluationTestWorld("Anna")
        NavTestApp(world.modules).walk(width, height) {
            go { selectTab(Destinations.RubricsAndClasses) }
            go { open(CreateRubricRoute) }
            CoroutineScope(Dispatchers.Main).launch {
                world.snackbarHostState.showSnackbar(MESSAGE, duration = SnackbarDuration.Indefinite)
            }
            test.mainClock.advanceTimeBy(500)
            val message = test.onNodeWithText(MESSAGE).assertIsDisplayed()
            val next = test.onNode(hasText("Next", substring = true) and hasClickAction())
            val end = message.getUnclippedBoundsInRoot().bottom
            assertTrue(end <= next.getUnclippedBoundsInRoot().top, "The message ends at $end in $width x $height")

            tap(next)
            assertWizardStep(2)
            message.assertIsDisplayed()
            tap(test.onNode(hasText("Back") and hasClickAction()))
            assertWizardStep(1)
        }
    }

    private companion object {
        const val MESSAGE = "12 descriptors had no level of their own and were joined with others. Check them in step 4."
    }
}
