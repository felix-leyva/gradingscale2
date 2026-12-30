package de.felixlf.gradingscale2.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ModerationSlots
import de.felixlf.gradingscale2.feature.importer.api.PreviewedShare
import de.felixlf.gradingscale2.feature.sharing.api.BlockQuestionEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationMenuEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.feature.sharing.api.PersonReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ModerationSlotsForTest {
    private val opened = mutableListOf<Pair<String, Any>>()
    private val id = ShareId.random()
    private val by = checkNotNull(SharerCode.parseOrNull("CCCCCCCCCCCCCCCCCCCCCC"))
    private val share = PreviewedShare(ImportPart.Rubrics, id.value, by.value, "R. Klein", "Oral exam")
    private val target = ModerationTarget(id, SharedType.Rubrics, by, "R. Klein", "Oral exam")

    private fun slotsFor(isAvailable: Boolean, use: @Composable ModerationSlots.() -> Unit = {}): ModerationSlots? {
        var slots: ModerationSlots? = null
        val modules = module {
            single { SharingAvailability(isAvailable) }
            single<ReportWindowEntry> { ReportWindowEntry { id, type, _ -> opened += "report" to (id to type) } }
            single<ModerationMenuEntry> { ModerationMenuEntry { target, _, _, _, _, _, _ -> opened += "menu" to target } }
            single<PersonReportWindowEntry> { PersonReportWindowEntry { target, _ -> opened += "person" to target } }
            single<BlockQuestionEntry> { BlockQuestionEntry { target, _, _ -> opened += "block" to target } }
        }
        // loadModules, not modules(): the compiler plugin would ask for fakes of the whole app.
        val app = koinApplication().apply { koin.loadModules(listOf(modules)) }
        runComposeUiTest {
            setContent {
                KoinIsolatedContext(app) {
                    slots = moderationSlotsFor()
                    slots?.use()
                }
            }
            waitForIdle()
        }
        return slots
    }

    @Composable
    private fun ModerationSlots.ShowAll(share: PreviewedShare) {
        reportWindow(share.part, share.shareId) {}
        menu(share, true, {}, {}, {}, {}, {})
        personReportWindow(share) {}
        blockQuestion(share, {}, {})
    }

    @Test
    fun withoutSharing_noPreviewGetsAnyOfThem() {
        assertNull(slotsFor(isAvailable = false) { ShowAll(share) })
        assertEquals(emptyList(), opened.toList())
    }

    @Test
    fun withSharing_eachIsAboutTheItemAndWhoSharedIt() {
        slotsFor(isAvailable = true) { ShowAll(share) }

        assertEquals(
            listOf("report" to (id to SharedType.Rubrics), "menu" to target, "person" to target, "block" to target),
            opened.distinct(),
        )
    }

    @Test
    fun aGradeScaleIsOne() {
        slotsFor(isAvailable = true) { ShowAll(share.copy(part = ImportPart.GradeScales, sharedBy = null)) }

        val scale = target.copy(type = SharedType.GradeScales, sharedBy = null)
        assertEquals(
            listOf("report" to (id to SharedType.GradeScales), "menu" to scale, "person" to scale, "block" to scale),
            opened.distinct(),
        )
    }

    @Test
    fun aCodeWhichIsNone_opensNothing() {
        slotsFor(isAvailable = true) {
            ShowAll(share.copy(shareId = "rubric"))
            menu(share.copy(sharerCode = "someone"), true, {}, {}, {}, {}, {})
            blockQuestion(share.copy(sharerCode = "someone"), {}, {})
        }

        assertEquals(emptyList(), opened.toList())
    }
}
