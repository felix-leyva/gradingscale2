package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingRules
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Nobody publishes without having accepted the sharing rules (#298). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShareRulesGateTest {

    private fun TestScope.firstShare(accepted: Int? = null): Pair<ShareTestRun, ShareUIModelImpl> {
        val run = ShareTestRun(this)
        run.rules.version.value = accepted
        return run to run.openWindow()
    }

    private fun TestScope.accept(sut: ShareUIModelImpl) {
        sut.sendCommand(ShareCommand.AcceptRules)
        runCurrent()
    }

    @Test
    fun beforeTheFirstShare_theRulesShowInsteadOfTheForm() = runTest {
        val (run, sut) = firstShare()

        val step = assertIs<ShareUIState.Rules>(sut.uiState.value)
        assertEquals(false, step.hasChanged)
        assertEquals(0, run.rules.writes)
    }

    @Test
    fun acceptingStoresTheRules_andShowsTheFormOfTheItem() = runTest {
        val (run, sut) = firstShare()

        accept(sut)

        assertEquals(SharingRules.VERSION, run.rules.version.value)
        assertEquals(ShareFixtures.rubric.name, sut.form.itemName)
    }

    @Test
    fun nothingIsSentFromTheStep() = runTest {
        val (run, sut) = firstShare()

        sut.submit()
        sut.sendCommand(ShareCommand.Leave)
        runCurrent()

        assertIs<ShareUIState.Rules>(sut.uiState.value)
        assertEquals(emptyList(), run.catalog.published)
        assertNull(run.rules.version.value)
    }

    @Test
    fun anOlderVersionShowsTheStepAsChanged() = runTest {
        val (_, sut) = firstShare(accepted = SharingRules.VERSION - 1)

        assertEquals(true, assertIs<ShareUIState.Rules>(sut.uiState.value).hasChanged)
    }

    @Test
    fun theCurrentAndANewerVersionGoStraightToTheForm() = runTest {
        listOf(SharingRules.VERSION, SharingRules.VERSION + 1).forEach { version ->
            val (run, sut) = firstShare(accepted = version)

            assertIs<ShareUIState.Form>(sut.uiState.value, "version $version")
            assertEquals(0, run.rules.writes)
        }
    }

    @Test
    fun aFailedStoreKeepsTheStep_andTheNextTryPasses() = runTest {
        val (run, sut) = firstShare()
        run.rules.isStoreBroken = true

        accept(sut)
        val step = assertIs<ShareUIState.Rules>(sut.uiState.value)
        assertEquals(true, step.hasFailed)
        assertEquals(false, step.isAccepting)

        run.rules.isStoreBroken = false
        accept(sut)
        assertIs<ShareUIState.Form>(sut.uiState.value)
    }

    @Test
    fun aSecondTapWhileTheAcceptanceIsStored_storesNothingMore() = runTest {
        val (run, sut) = firstShare()
        val write = CompletableDeferred<Unit>().also { run.rules.gate = it }

        accept(sut)
        accept(sut)
        assertEquals(true, assertIs<ShareUIState.Rules>(sut.uiState.value).isAccepting)
        write.complete(Unit)
        runCurrent()

        assertEquals(1, run.rules.writes)
        assertIs<ShareUIState.Form>(sut.uiState.value)
    }

    @Test
    fun somethingWhichCannotBeSharedSaysSoWithoutAskingForTheRules() = runTest {
        val run = ShareTestRun(this)
        run.rules.version.value = null
        run.rubric.value = null

        val sut = run.openWindow()

        assertIs<ShareUIState.Blocked>(sut.uiState.value)
    }
}
