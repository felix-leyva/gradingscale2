package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.NoGradeScalesPlaceholder
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedPhoneTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test

/** The "?" and the gear of the weighted calculator, mostly in German (#396); renders only when PREVIEW_OUTPUT_DIR is set. */
class WeightedTopSettingsRenderTest {
    private enum class Part { PhoneTop, PhoneTopNoneChosen, WideTop, NoScales }

    private data class Render(
        val widthDp: Int,
        val fontScale: Float = 1f,
        val dark: Boolean = false,
        val part: Part = Part.PhoneTop,
        val language: String = "de",
    ) {
        val name = "weighted-${part.name.lowercase()}-$widthDp-$language-${(fontScale * 100).toInt()}-${if (dark) "dark" else "light"}.png"
    }

    /** The wide top without a rail is that of a half-folded tablet: from 840 dp less the list pane. */
    private val renders = listOf(320, 360, 390).flatMap { width -> listOf(1f, 1.3f, 2f).map { Render(width, it) } } +
        Render(390, dark = true) +
        Render(390, fontScale = 1.3f, part = Part.PhoneTopNoneChosen) +
        Render(360, part = Part.PhoneTopNoneChosen, language = "es") +
        Render(320, part = Part.PhoneTopNoneChosen, language = "en") +
        Render(536, part = Part.WideTop) +
        Render(536, fontScale = 1.3f, part = Part.WideTop) +
        Render(390, part = Part.NoScales) +
        Render(320, fontScale = 2f, part = Part.NoScales)

    @Test
    fun renderPreviews() {
        val before = Locale.getDefault()
        try {
            ComposePreviewRenderer.renderIfEnabled(subdir = "issue-396") {
                renders.forEach { render ->
                    Locale.setDefault(Locale.forLanguageTag(render.language))
                    render(PreviewRenderConfig(render.name, render.widthDp, 480, density = 1.5f, render.fontScale)) { Top(render) }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Top(render: Render) = AppTheme(darkTheme = render.dark) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (render.part) {
                Part.PhoneTop -> WeightedPhoneTop(weightedCalculatorPreviewState(), {}, {}, {}, Modifier.padding(16.dp))
                Part.PhoneTopNoneChosen -> WeightedPhoneTop(noneChosen(), {}, {}, {}, Modifier.padding(16.dp))
                Part.WideTop -> WeightedWideTop(weightedCalculatorPreviewState(), {}, {}, Modifier.padding(24.dp))
                Part.NoScales -> NoGradeScalesPlaceholder(onOpenSettings = {})
            }
        }
    }

    /** A new device, with a scale to choose and no grade yet. */
    private fun noneChosen() = WeightCalculatorUIState(
        gradeScaleNameAndIds = weightedCalculatorPreviewState().gradeScaleNameAndIds,
        selectedGradeScale = null,
        grades = persistentListOf(),
        selectedGrade = null,
    )
}
