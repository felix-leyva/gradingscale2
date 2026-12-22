package de.felixlf.gradingscale2.features.rubric

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.features.rubric.a11y.RubricA11yFrameContent
import de.felixlf.gradingscale2.features.rubric.a11y.RubricA11yScreen
import de.felixlf.gradingscale2.features.rubric.a11y.rubricA11yEditorScreens
import de.felixlf.gradingscale2.features.rubric.a11y.rubricA11yEvaluationScreens
import de.felixlf.gradingscale2.features.rubric.a11y.rubricA11yGradingScreens
import de.felixlf.gradingscale2.features.rubric.a11y.rubricA11yNewEvaluationScreens
import de.felixlf.gradingscale2.features.rubric.a11y.rubricA11yWizardScreens
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Issue #24 evidence: every rubric screen at 320/360 dp × 130/200 % and in dark mode (phone), plus desktop at
 * 1280 dp. Opt-in like every render test: without `PREVIEW_OUTPUT_DIR` it renders nothing, so CI pays nothing.
 */
class RubricA11yPreviewRenderTest {

    @Test
    fun renderMatrix() {
        val screens = rubricA11yWizardScreens() + rubricA11yEditorScreens() + rubricA11yEvaluationScreens() +
            rubricA11yNewEvaluationScreens() + rubricA11yGradingScreens()

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-24") {
            screens.forEach { screen -> screen.renderEachVariant { config, content -> render(config, content) } }
        }

        if (PreviewOutputResolver.resolve() != null) {
            assertEquals(screens.sumOf { it.variants.size }, renderedFiles.size)
            assertEquals(renderedFiles.size, renderedFiles.map { it.name }.toSet().size, "File names must be unique")
            assertTrue(renderedFiles.all { it.exists() && it.length() > 0L })
        } else {
            assertTrue(renderedFiles.isEmpty())
        }
    }

    private fun RubricA11yScreen.renderEachVariant(render: (PreviewRenderConfig, @Composable () -> Unit) -> Unit) {
        variants.forEach { variant ->
            val config = PreviewRenderConfig(
                filename = "$name--${variant.tag}.png",
                widthDp = variant.widthDp,
                heightDp = variant.heightDp,
                density = variant.density,
                fontScale = variant.fontScale,
            )
            render(config) { RubricA11yFrameContent(frame = frame, variant = variant, content = content) }
        }
    }
}
