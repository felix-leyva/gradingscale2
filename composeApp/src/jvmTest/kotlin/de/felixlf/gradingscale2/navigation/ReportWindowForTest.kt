package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private typealias ReportWindowLambda = @Composable (ImportPart, String, () -> Unit) -> Unit

@OptIn(ExperimentalTestApi::class)
class ReportWindowForTest {
    private val opened = mutableListOf<Pair<ShareId, SharedType>>()
    private val id = ShareId.random()

    private fun windowFor(isAvailable: Boolean, part: ImportPart, shareId: String): ReportWindowLambda? {
        var window: ReportWindowLambda? = null
        val modules = module {
            single { SharingAvailability(isAvailable) }
            single<ReportWindowEntry> { ReportWindowEntry { id, type, _ -> opened += id to type } }
        }
        // loadModules, not modules(): the compiler plugin would ask for fakes of the whole app.
        val app = koinApplication().apply { koin.loadModules(listOf(modules)) }
        runComposeUiTest {
            setContent {
                KoinIsolatedContext(app) {
                    window = reportWindowFor()
                    window?.invoke(part, shareId) {}
                }
            }
            waitForIdle()
        }
        return window
    }

    @Test
    fun withoutSharing_noPreviewGetsAReportWindow() {
        assertNull(windowFor(isAvailable = false, ImportPart.Rubrics, id.value))
        assertEquals(emptyList(), opened.toList())
    }

    @Test
    fun withSharing_theWindowOpensForTheItemOfThatPart() {
        windowFor(isAvailable = true, ImportPart.Rubrics, id.value)
        windowFor(isAvailable = true, ImportPart.GradeScales, id.value)

        assertEquals(listOf(id to SharedType.Rubrics, id to SharedType.GradeScales), opened.distinct())
    }

    @Test
    fun aCodeWhichIsNone_opensNothing() {
        windowFor(isAvailable = true, ImportPart.Rubrics, "rubric")

        assertEquals(emptyList(), opened.toList())
    }
}
