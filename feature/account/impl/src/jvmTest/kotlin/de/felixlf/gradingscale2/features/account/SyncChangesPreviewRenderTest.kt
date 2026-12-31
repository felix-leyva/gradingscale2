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
import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.features.account.syncchanges.SetAsideContent
import de.felixlf.gradingscale2.features.account.syncchanges.SetAsideDeleteContent
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesContent
import de.felixlf.gradingscale2.features.account.syncchanges.previewLevelsGone
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.features.account.syncchanges.previewRubricBack
import de.felixlf.gradingscale2.features.account.syncchanges.previewScaleGone
import de.felixlf.gradingscale2.features.account.syncchanges.previewSetAside
import de.felixlf.gradingscale2.features.account.syncchanges.previewSyncChanges
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.SidePanelSurface
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test

/** PNGs of "What sync changed" and of the grades it set aside; renders only when PREVIEW_OUTPUT_DIR is set. */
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

    /** What screen 15 does not show: two criteria and evaluations, long names, a typed percentage and a damaged grade. */
    private val mixed = SyncNotice.GradesSetAside(
        id = 6,
        subject = rubric,
        device = null,
        rubricName = "Mündliche Abschlussprüfung Französisch",
        grades = persistentListOf(
            setAsideGrade(
                studentName = "Maximiliane-Charlotte Hohenzollern-Schwarzenberg",
                criterionName = "Aussprache und Betonung im zusammenhängenden Vortrag",
                evaluationName = "Zweite Klassenarbeit",
                levelName = "Sehr gut mit Auszeichnung",
                levelText = "Spricht durchgehend verständlich und betont sicher, auch in längeren Sätzen.",
            ),
            setAsideGrade(studentId = "b", studentName = "Mia Schulz", criterionId = "c2", percent = 0.875, exactPercent = 0.875),
            setAsideGrade(
                studentId = "c",
                studentName = "Jonas Weber",
                evaluationId = "e2",
                criterionName = null,
                levelName = null,
                percent = null,
                exactPercent = 7.0,
            ),
        ),
        isSeen = false,
    )

    /** Both texts of a deleted grade scale. */
    private val scaleGone = SyncChangesUIState(
        isLoaded = true,
        changes = persistentListOf<SyncNotice>(
            previewScaleGone(id = 2, isScaleLocked = false),
            previewScaleGone(id = 1, isScaleLocked = true),
        ).toSyncChanges(),
    )

    /** The three texts of a rubric that is back. */
    private val rubricBack = SyncChangesUIState(
        isLoaded = true,
        changes = DeletedWhere.entries.mapIndexed { index, deleted -> previewRubricBack(id = 3L - index, deleted = deleted) }
            .toImmutableList<SyncNotice>()
            .toSyncChanges(),
    )

    /** The list of the design with a rubric that is back. */
    private val listWithRubricBack = SyncChangesUIState(
        isLoaded = true,
        changes = (previewSyncChanges().changes.map { it.notice } + previewRubricBack(id = 9, deleted = DeletedWhere.ELSEWHERE))
            .sortedBy { it is SyncNotice.NotAccepted }
            .toImmutableList()
            .toSyncChanges(),
        isAllElseSynced = true,
    )

    private val states = mapOf(
        "14-rubric-back" to rubricBack,
        "14-list-rubric-back" to listWithRubricBack,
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
                    render(PreviewRenderConfig("phone-$name-$theme.png", 390, 844, density = 1.5f)) { Phone(dark) { List(state, 24) } }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1280, 800, density = 1f)) { Desktop(dark) { List(state, 20) } }
                }
                render(PreviewRenderConfig("small-320-font200-$name.png", 320, 1600, density = 1.5f, fontScale = 2f)) {
                    Phone(false) { List(state, 24) }
                }
            }
            render(PreviewRenderConfig("small-320x640-font200-14-list.png", 320, 640, density = 1.5f, fontScale = 2f)) {
                Phone(false) { List(previewSyncChanges(), 24) }
            }
        }
    }

    /** Screen 15 and the question before the grades are deleted. */
    @Test
    fun renderSetAsideGrades() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "set-aside") {
            val screens = mapOf<String, @Composable (padding: Int, layout: AdaptiveLayout) -> Unit>(
                "15-grades" to { padding, _ -> Grades(previewSetAside(2, false), padding) },
                "15-mixed" to { padding, _ -> Grades(mixed, padding) },
                "15-delete" to { _, layout -> SetAsideDeleteContent(gradeCount = 2, layout = layout) },
            )
            screens.forEach { (name, screen) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(PreviewRenderConfig("phone-$name-$theme.png", 390, 844, density = 1.5f)) {
                        Phone(dark) { screen(24, AdaptiveLayout.Phone) }
                    }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1280, 800, density = 1f)) {
                        Desktop(dark) { screen(20, AdaptiveLayout.Desktop) }
                    }
                }
                render(PreviewRenderConfig("small-320-font200-$name.png", 320, 1600, density = 1.5f, fontScale = 2f)) {
                    Phone(false) { screen(24, AdaptiveLayout.Phone) }
                }
                render(PreviewRenderConfig("small-320x640-font200-$name.png", 320, 640, density = 1.5f, fontScale = 2f)) {
                    Phone(false) { screen(24, AdaptiveLayout.Phone) }
                }
            }
        }
    }

    @Composable
    private fun List(state: SyncChangesUIState, padding: Int) = SyncChangesContent(state, contentPadding = PaddingValues(padding.dp))

    @Composable
    private fun Grades(setAside: SyncNotice.GradesSetAside, padding: Int) =
        SetAsideContent(setAside, contentPadding = PaddingValues(padding.dp))

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, content: @Composable () -> Unit) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    content = content,
                )
            }
        }
    }

    /** The panel by hand, beside a stand-in for the rail. */
    @Composable
    private fun Desktop(dark: Boolean, content: @Composable () -> Unit) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxSize()) {
                Surface(Modifier.width(80.dp).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainer) {}
                Box(Modifier.fillMaxSize().padding(start = 8.dp, bottom = 12.dp), contentAlignment = Alignment.BottomStart) {
                    SidePanelSurface(
                        title = stringResource(Res.string.sync_changes_title),
                        modifier = Modifier.width(420.dp).heightIn(max = 776.dp),
                        content = content,
                    )
                }
            }
        }
    }
}
