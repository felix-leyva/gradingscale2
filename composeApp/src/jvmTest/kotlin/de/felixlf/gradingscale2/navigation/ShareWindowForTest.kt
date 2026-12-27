package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ShareWindowForTest {
    private val opened = mutableListOf<ShareTarget>()

    private fun windowFor(isAvailable: Boolean): (@Composable (String, () -> Unit) -> Unit)? {
        var window: (@Composable (String, () -> Unit) -> Unit)? = null
        val modules = module {
            single { SharingAvailability(isAvailable) }
            single<ShareWindowEntry> { ShareWindowEntry { target, _, _ -> opened += target } }
        }
        // loadModules, not modules(): the compiler plugin would ask for fakes of the whole app.
        val app = koinApplication().apply { koin.loadModules(listOf(modules)) }
        runComposeUiTest {
            setContent {
                KoinIsolatedContext(app) {
                    window = shareWindowFor(ShareTarget::Rubric)
                    window?.invoke("rubric") {}
                }
            }
            waitForIdle()
        }
        return window
    }

    @Test
    fun withoutAServer_noScreenGetsAShareWindow() {
        assertNull(windowFor(isAvailable = false))
        assertEquals(emptyList(), opened.toList())
    }

    @Test
    fun withAServer_theWindowOpensForTheItem() {
        windowFor(isAvailable = true)

        assertEquals<List<ShareTarget>>(listOf(ShareTarget.Rubric("rubric")), opened.distinct())
    }
}
