package de.felixlf.gradingscale2.entities.features.sharing

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SharingRulesUIModelTest {
    private val rules = FakeAcceptedRules().apply { version.value = null }

    private fun TestScope.model(): SharingRulesUIModelImpl {
        val model = SharingRulesUIModelImpl(
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            getAcceptedRules = rules.get,
            acceptRules = rules.accept,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    @Test
    fun onlyAnOlderVersionCountsAsChanged() = runTest {
        val model = model()
        assertEquals(false, model.uiState.value.hasChanged)

        rules.version.value = SharingRules.VERSION - 1

        assertEquals(true, model.uiState.value.hasChanged)
    }

    @Test
    fun acceptingSaysSoOnce_afterItIsStored() = runTest {
        val model = model()
        val write = CompletableDeferred<Unit>().also { rules.gate = it }

        model.eventFlow().test {
            model.sendCommand(SharingRulesCommand.Accept)
            model.sendCommand(SharingRulesCommand.Accept)
            expectNoEvents()
            assertEquals(true, model.uiState.value.isAccepting)

            write.complete(Unit)

            assertEquals(SharingRulesEvent.Accepted, awaitItem())
            expectNoEvents()
        }
        assertEquals(1, rules.writes)
    }

    @Test
    fun aFailedStoreIsSaidInTheStep_andCanBeTriedAgain() = runTest {
        val model = model()
        rules.isStoreBroken = true

        model.eventFlow().test {
            model.sendCommand(SharingRulesCommand.Accept)
            expectNoEvents()
            assertEquals(SharingRulesUIState(hasFailed = true), model.uiState.value)

            rules.isStoreBroken = false
            model.sendCommand(SharingRulesCommand.Accept)

            assertEquals(SharingRulesEvent.Accepted, awaitItem())
            assertEquals(false, model.uiState.value.hasFailed)
        }
    }
}
