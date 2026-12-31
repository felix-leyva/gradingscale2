package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.LONG_SCALE_NAME
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.grades
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.longSummary
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.shortSummary
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedHeroSummaryCard
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedPhoneTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test

/** The result card of the weighted calculator (#401); renders only when PREVIEW_OUTPUT_DIR is set. */
class WeightedHeroSummaryCardRenderTest {
    private enum class Content { Long, Short, Empty, PhoneTop, WideTop }

    private data class Render(
        val content: Content,
        val widthDp: Int,
        val fontScale: Float = 1f,
        val language: String = "de",
        val dark: Boolean = false,
    ) {
        val heightDp = if (content == Content.PhoneTop || content == Content.WideTop) 900 else 560
        val name = "${content.name.lowercase()}-$widthDp-$language-${(fontScale * 100).toInt()}-${if (dark) "dark" else "light"}.png"
    }

    private val renders = listOf(Content.Long, Content.Short, Content.Empty, Content.PhoneTop).flatMap { content ->
        listOf(320, 360, 390).flatMap { width -> listOf(1f, 1.3f, 2f).map { Render(content, width, it) } }
    } +
        listOf("en", "es").flatMap { listOf(Render(Content.Long, 320, 2f, it), Render(Content.Long, 390, 1f, it)) } +
        Render(Content.Long, 320, 2f, dark = true) +
        Render(Content.Long, 390, dark = true) +
        listOf(536, 800).flatMap { width -> listOf(1f, 1.3f, 2f).map { Render(Content.WideTop, width, it) } }

    @Test
    fun renderPreviews() {
        val before = Locale.getDefault()
        try {
            ComposePreviewRenderer.renderIfEnabled(subdir = "issue-401") {
                renders.forEach { render ->
                    Locale.setDefault(Locale.forLanguageTag(render.language))
                    val config = PreviewRenderConfig(render.name, render.widthDp, render.heightDp, density = 1.5f, render.fontScale)
                    render(config) { Preview(render) }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Preview(render: Render) = AppTheme(darkTheme = render.dark) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (render.content) {
                Content.Long, Content.Short, Content.Empty -> Card(render.content)
                Content.PhoneTop -> WeightedPhoneTop(weightedCalculatorPreviewState(), {}, {}, {}, Modifier.padding(16.dp))
                Content.WideTop -> WeightedWideTop(weightedCalculatorPreviewState(), {}, {}, Modifier.padding(24.dp))
            }
        }
    }

    @Composable
    private fun Card(content: Content) = WeightedHeroSummaryCard(
        weightedGradeSummary = when (content) {
            Content.Long -> longSummary
            Content.Short -> shortSummary
            else -> null
        },
        weightedGrades = if (content == Content.Empty) persistentListOf() else grades,
        totalWeight = if (content == Content.Short) 3.0 else 40.25,
        scaleName = if (content == Content.Short) "Hamburg" else LONG_SCALE_NAME,
        modifier = Modifier.padding(16.dp),
    )
}
