package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilExactlyOneExists
import de.felixlf.gradingscale2.account.AccountProbes
import de.felixlf.gradingscale2.account.InAppAccountDevices
import de.felixlf.gradingscale2.account.InAppSyncNotices
import de.felixlf.gradingscale2.account.accountTripwires
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld.Companion.RUBRIC_ID
import de.felixlf.gradingscale2.synchost.RubricArrivalBus
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** Another device changes the rubric that is open in the editor (#122): the real editor, bus and message place of the app. */
@OptIn(ExperimentalTestApi::class)
class OtherDeviceInEditorTest {
    private var world = EvaluationTestWorld("Anna")
    private val bus = RubricArrivalBus()
    private val notices = InAppSyncNotices()

    private val account = AccountProbes()
    private val switchedOn = account.entries + account.switchedOn + module {
        single<RubricArrivals> { bus }
        single<SyncNotices> { notices }
        single<AccountDevices> {
            InAppAccountDevices(
                AccountDevice("here", "Pixel 8", DeviceKind.Phone, lastSeen = 0),
                AccountDevice("windows", "Windows", DeviceKind.Computer, lastSeen = 0),
            )
        }
    }

    private fun PathSteps.openEditor() {
        tapTab("Rubrics & Classes")
        tapTab("Rubrics")
        tapText("Oral exam")
    }

    /** A pull: stored first, told afterwards. */
    private fun PathSteps.pull(change: (Rubric) -> Rubric) {
        test.runOnIdle {
            world.rubrics.update { stored -> stored.map(change).toImmutableList() }
            bus.arrived(RubricArrival(RUBRIC_ID, "windows"))
        }
        test.waitForIdle()
    }

    private fun PathSteps.assertNote(text: String) {
        test.waitUntilExactlyOneExists(hasText(text))
        test.onNodeWithText("OK").assertIsDisplayed()
    }

    private fun PathSteps.assertNoNote() {
        test.mainClock.advanceTimeBy(1_000)
        test.onNodeWithText("from Windows", substring = true).assertDoesNotExist()
    }

    private fun PathSteps.assertField(text: String) {
        test.onNode(hasSetTextAction() and hasText(text)).assertIsDisplayed()
    }

    private fun PathSteps.type(old: String, new: String) = test.onNode(hasSetTextAction() and hasText(old)).performTextReplacement(new)

    private fun showForeignMessage() = CoroutineScope(Dispatchers.Main).launch {
        world.snackbarHostState.showSnackbar(FOREIGN, duration = SnackbarDuration.Indefinite)
    }

    private fun Rubric.withGrammar() = copy(
        criteria = persistentListOf(
            Criterion(id = "c1", name = "Fluency", weight = 0.5),
            Criterion(id = "c2", name = "Grammar", weight = 0.5),
        ),
    )

    @Test
    fun `The change is shown and named, and nothing is written back`() = listOf(400, 1280).forEach { width ->
        world = EvaluationTestWorld("Anna")
        NavTestApp(world.modules + switchedOn).walk(width, 1000) {
            openEditor()
            pull { it.withGrammar() }

            assertField("Grammar")
            assertNote("Updated from Windows: criteria.")
            tapText("OK")
            assertNoNote()
            back()
            letPass(2_000)
        }
        assertEquals(emptyList(), world.savedRubrics)
    }

    @Test
    fun `What is being typed stays, and the save keeps the change of the other device`() {
        NavTestApp(world.modules + switchedOn).walk(400, 1000) {
            openEditor()
            type("Oral exam", "Typed here")
            test.runOnIdle { notices.add(combinedNotice(id = 7)) }
            pull { it.withGrammar() }

            assertField("Typed here")
            assertField("Grammar")
            assertNote("Combined with changes from Windows: criteria.")
            tapText("OK")
            letPass(1_000)
        }
        val stored = world.rubrics.value.single()
        assertEquals("Typed here" to listOf("Fluency", "Grammar"), stored.name to stored.criteria.map { it.name })
        assertEquals(listOf(setOf(7L)), notices.seen)
    }

    /** #372: the pause after the last letter was long enough to save it. */
    @Test
    fun `What is being typed stays in its field and is saved again, also when it was saved already`() {
        NavTestApp(world.modules + switchedOn).walk(400, 1000) {
            openEditor()
            type("Oral exam", "Typed he")
            letPass(1_000)
            assertEquals("Typed he", world.rubrics.value.single().name)
            pull { it.copy(name = "Theirs") }

            assertField("Typed he")
            letPass(1_000)
            assertEquals("Typed he", world.rubrics.value.single().name)
            type("Typed he", "Typed here")
            letPass(1_000)
            assertNoNote()
        }
        assertEquals("Typed here", world.rubrics.value.single().name)
    }

    @Test
    fun `A change while another tab is open is there on return, and its note waits for the message that is shown`() {
        NavTestApp(world.modules + switchedOn).walk(400, 1000) {
            openEditor()
            tapTab("Calculator")
            letPass(11_000)
            pull { it.withGrammar() }
            showForeignMessage()
            tapTab("Rubrics & Classes")

            assertField("Grammar")
            test.onNodeWithText(FOREIGN).assertIsDisplayed()
            assertNoNote()
            test.runOnIdle { world.snackbarHostState.currentSnackbarData?.dismiss() }
            assertNote("Updated from Windows: criteria.")

            tapTab("Calculator")
            assertNoNote()
            tapTab("Rubrics & Classes")
            assertNote("Updated from Windows: criteria.")
        }
    }

    @Test
    fun `A second change before OK makes one note of both`() {
        NavTestApp(world.modules + switchedOn).walk(400, 1000) {
            openEditor()
            pull { it.withGrammar() }
            pull { it.copy(name = "Oral exam 9b") }

            assertNote("Updated from Windows: name, criteria.")
            assertField("Oral exam 9b")
            tapText("OK")
            assertNoNote()
        }
    }

    /** The scale it would go back to is no longer the one before. */
    @Test
    fun `Another scale from the other device ends the Undo of the one chosen here`() {
        NavTestApp(world.modules + switchedOn).walk(400, 1000) {
            world.rubrics.update { stored -> stored.map { it.copy(gradeScaleId = TestGradeScales.second.id) }.toImmutableList() }
            openEditor()
            tapText("Scale second")
            tap(test.onAllNodes(hasText("Scale first", substring = true) and hasClickAction()).onLast())
            test.waitUntilExactlyOneExists(hasText("Undo"))
            letPass(1_000)
            pull { it.copy(gradeScaleId = TestGradeScales.second.id) }

            assertNote("Updated from Windows: levels.")
            test.onNodeWithText("Undo").assertDoesNotExist()
        }
    }

    /** In a release nothing of sync is asked for, and a rubric that changes below the editor stays unseen, as before. */
    @Test
    fun `With the release switch off nobody listens`() {
        NavTestApp(world.modules + accountTripwires).walk(400, 1000) {
            openEditor()
            type("Fluency", "Speaking")
            pull { it.copy(subject = "French") }
            letPass(1_000)
            tapTab("Calculator")
            tapTab("Rubrics & Classes")

            assertNoNote()
            assertField("Speaking")
            back()
        }
        assertEquals(listOf("Speaking"), world.savedRubrics.map { it.criteria.single().name })
    }

    private fun combinedNotice(id: Long) = SyncNotice.RubricCombined(
        id = id,
        subject = RowKey(SyncCollectionType.Rubrics, persistentListOf(RUBRIC_ID)),
        device = null,
        rubricName = "Oral exam",
        taken = persistentSetOf(RubricPart.Criteria),
        overruled = persistentSetOf(),
    )

    private companion object {
        /** Stays until it is dismissed. */
        const val FOREIGN = "Message of another screen"
    }
}
