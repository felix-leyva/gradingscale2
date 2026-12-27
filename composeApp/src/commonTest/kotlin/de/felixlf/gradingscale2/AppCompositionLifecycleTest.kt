package de.felixlf.gradingscale2

import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import de.felixlf.gradingscale2.di.mainModule
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.navigation.AppNavController
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.rememberAppNavController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.core.annotation.KoinInternalApi
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppCompositionLifecycleTest {
    /** Without the instances created at start: on Android one needs an Application, which a host test has not. */
    private fun mainModuleApp() = koinApplication(createEagerInstances = false) { modules(mainModule) }

    @OptIn(KoinInternalApi::class)
    @Test
    fun mainModuleDoesNotRegisterCompositionScopedAppNavControllerOrAppStateAsSingletons() {
        val koinApp = mainModuleApp()
        try {
            assertNull(
                koinApp.koin.getOrNull<AppNavController>(),
                "AppNavController should be composition-scoped, not a process-wide Koin singleton",
            )
            val registeredAppStates = koinApp.koin.instanceRegistry.instances.values.filter { factory ->
                factory.beanDefinition.primaryType == AppState::class ||
                    AppState::class in factory.beanDefinition.secondaryTypes
            }
            assertTrue(
                registeredAppStates.isEmpty(),
                "AppState should be composition-scoped, not registered in mainModule",
            )
        } finally {
            koinApp.close()
        }
    }

    @Test
    fun eachCompositionHasItsOwnAppNavController() = runTest {
        suspend fun newController() = backgroundScope.launchMolecule(RecompositionMode.Immediate) { rememberAppNavController() }.first()
        val controller1 = newController()
        val controller2 = newController()

        assertNotSame(controller1, controller2)
        controller2.selectTab(Destinations.GradeScaleCalculator)

        assertEquals(Destinations.GradeScaleCalculator, controller2.current)
        assertEquals(Destinations.GradeScaleList, controller1.current)
    }

    @Test
    fun rubricsScreenEntryIsRegisteredInMainModule() {
        val koinApp = mainModuleApp()
        try {
            assertNotNull(
                koinApp.koin.getOrNull<RubricListScreenEntry>(),
                "RubricListScreenEntry should be registered in mainModule",
            )
        } finally {
            koinApp.close()
        }
    }
}
