package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_tab_other
import de.felixlf.gradingscale2.core.ui.resources.classes_add_tab_paste
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_mode_one_per_grade
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Issue #47 step 0 (OQ-10 A′): the shared control alone with the rubric and the classes labels, each index selected, at
 * the hardest phone size (320 dp × 200 %) light and dark, the default size as reference, and in the desktop dialog
 * configuration (40 dp, at most 440 dp) at the narrowest desktop content width (760 dp). Phone: on the sheet colour with
 * the sheet's 16 dp body padding, so a segment is 144 dp wide at 320 dp. Opt-in: without `PREVIEW_OUTPUT_DIR` it renders
 * nothing.
 */
class AppSegmentedButtonRowRenderTest {

    @Test
    fun renderMatrix() {
        val renders = LabelSet.entries.flatMap { labels ->
            listOf(0, 1).flatMap { selectedIndex -> Variant.entries.map { variant -> Render(labels, selectedIndex, variant) } }
        }

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-47") {
            renders.forEach { item -> render(item.config()) { SegmentedFrame(item) } }
        }

        if (PreviewOutputResolver.resolve() != null) {
            assertEquals(renders.size, renderedFiles.size)
            assertEquals(renderedFiles.size, renderedFiles.map { it.name }.toSet().size, "File names must be unique")
            assertTrue(renderedFiles.all { it.exists() && it.length() > 0L })
        } else {
            assertTrue(renderedFiles.isEmpty())
        }
    }

    private enum class LabelSet { Rubric, Classes }

    private enum class Variant(val tag: String, val widthDp: Int, val fontScale: Float, val darkTheme: Boolean, val isDesktop: Boolean) {
        Phone320Huge("320dp-200-light", widthDp = 320, fontScale = 2f, darkTheme = false, isDesktop = false),
        Phone320HugeDark("320dp-200-dark", widthDp = 320, fontScale = 2f, darkTheme = true, isDesktop = false),
        Phone360("360dp-100-light", widthDp = 360, fontScale = 1f, darkTheme = false, isDesktop = false),
        Desktop760("760dp-100-light", widthDp = 760, fontScale = 1f, darkTheme = false, isDesktop = true),
        Desktop760Dark("760dp-100-dark", widthDp = 760, fontScale = 1f, darkTheme = true, isDesktop = true),
    }

    private data class Render(val labels: LabelSet, val selectedIndex: Int, val variant: Variant) {
        fun config() = PreviewRenderConfig(
            filename = "segmented-${labels.name.lowercase()}-selected$selectedIndex--${variant.tag}.png",
            widthDp = variant.widthDp,
            heightDp = RENDER_HEIGHT_DP,
            density = if (variant.isDesktop) 1f else 1.5f,
            fontScale = variant.fontScale,
        )
    }

    @Composable
    private fun SegmentedFrame(item: Render) = AppTheme(darkTheme = item.variant.darkTheme) {
        val isDesktop = item.variant.isDesktop
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().background(if (isDesktop) colors.surfaceContainerHigh else colors.surfaceContainerLow)) {
            AppSegmentedButtonRow(
                labels = labelsOf(item.labels),
                selectedIndex = item.selectedIndex,
                onSelect = {},
                groupLabel = "Group",
                modifier = if (isDesktop) Modifier.padding(24.dp).widthIn(max = 440.dp) else Modifier.padding(16.dp),
                minHeight = if (isDesktop) 40.dp else 48.dp,
            )
        }
    }

    @Composable
    private fun labelsOf(labels: LabelSet) = when (labels) {
        LabelSet.Rubric -> {
            val onePerGrade = stringResource(Res.string.rubric_levels_mode_one_per_grade)
            val custom = stringResource(Res.string.rubric_levels_mode_custom)
            remember(onePerGrade, custom) { persistentListOf(onePerGrade, custom) }
        }
        LabelSet.Classes -> {
            val paste = stringResource(Res.string.classes_add_tab_paste)
            val other = stringResource(Res.string.classes_add_tab_other)
            remember(paste, other) { persistentListOf(paste, other) }
        }
    }

    private companion object {
        /** Phone renders are at least 480 dp tall (#46 lesson), so wrapped two-line segments are never cut. */
        const val RENDER_HEIGHT_DP = 480
    }
}
