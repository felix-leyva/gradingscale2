package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_changes_title
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesContent
import de.felixlf.gradingscale2.features.account.syncchanges.previewLevelsGone
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.features.account.syncchanges.previewScaleGone
import de.felixlf.gradingscale2.features.account.syncchanges.previewSetAside
import de.felixlf.gradingscale2.features.account.syncchanges.previewSyncChanges
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.SidePanelSurface
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test

/** PNGs of "What sync changed"; renders only when PREVIEW_OUTPUT_DIR is set. */
class SyncChangesPreviewRenderTest {
    private val rubric = previewRowKey(SyncCollectionType.Rubrics, "r")

    /** After OK: only the set-aside line stays. */
    private val seen = SyncChangesUIState(isLoaded = true, changes = persistentListOf<SyncNotice>(previewSetAside(2, true)).toSyncChanges())

    /** The sentences which the screen of the design does not show. */
    private val others = SyncChangesUIState(
        isLoaded = true,
        changes = persistentListOf(
            SyncNotice.DeletedElsewhere(5, previewRowKey(SyncCollectionType.Classes, "c"), null, "8a", null, 1, 4),
            SyncNotice.RubricCombined(
                3,
                rubric,
                null,
                "Oral exam",
                persistentSetOf(RubricPart.Name, RubricPart.Descriptors),
                persistentSetOf(RubricPart.Descriptors, RubricPart.Levels),
            ),
            previewSetAside(id = 2, isSeen = false, count = 1),
            SyncNotice.LevelsGone(4, rubric, null, "Oral exam", gradeCount = 1),
            previewLevelsGone(id = 1),
            SyncNotice.NotAccepted(previewRowKey(SyncCollectionType.Students, "s"), "Lena Hoffmann", null, false, "X"),
            SyncNotice.NotAccepted(rubric, "Presentation", null, isDeletion = true, code = "X"),
        ).toSyncChanges(),
        reportNotOpened = rubric,
    )

    /** Both texts of a deleted grade scale. */
    private val scaleGone = SyncChangesUIState(
        isLoaded = true,
        changes = persistentListOf<SyncNotice>(
            previewScaleGone(id = 2, isScaleLocked = false),
            previewScaleGone(id = 1, isScaleLocked = true),
        ).toSyncChanges(),
    )

    private val states = mapOf(
        "14-list" to previewSyncChanges(),
        "14-after-ok" to seen,
        "14-other-sentences" to others,
        "14-scale-gone" to scaleGone,
        "14-empty" to SyncChangesUIState(isLoaded = true),
    )

    @Test
    fun renderList() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "sync-changes") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(PreviewRenderConfig("phone-$name-$theme.png", 390, 844, density = 1.5f)) { Phone(dark, state) }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1280, 800, density = 1f)) { Desktop(dark, state) }
                }
                render(PreviewRenderConfig("small-320-font200-$name.png", 320, 1600, density = 1.5f, fontScale = 2f)) {
                    Phone(false, state)
                }
            }
            render(PreviewRenderConfig("small-320x640-font200-14-list.png", 320, 640, density = 1.5f, fontScale = 2f)) {
                Phone(false, previewSyncChanges())
            }
        }
    }

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: SyncChangesUIState) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    SyncChangesContent(state, contentPadding = PaddingValues(24.dp))
                }
            }
        }
    }

    /** The panel by hand, beside a stand-in for the rail. */
    @Composable
    private fun Desktop(dark: Boolean, state: SyncChangesUIState) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxSize()) {
                Surface(Modifier.width(80.dp).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainer) {}
                Box(Modifier.fillMaxSize().padding(start = 8.dp, bottom = 12.dp), contentAlignment = Alignment.BottomStart) {
                    SidePanelSurface(
                        title = stringResource(Res.string.sync_changes_title),
                        modifier = Modifier.width(420.dp).heightIn(max = 776.dp),
                    ) { SyncChangesContent(state, contentPadding = PaddingValues(20.dp)) }
                }
            }
        }
    }
}
