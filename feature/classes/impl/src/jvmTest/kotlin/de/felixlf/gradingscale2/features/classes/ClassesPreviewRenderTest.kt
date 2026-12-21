package de.felixlf.gradingscale2.features.classes

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.features.classes.render.ClassesRenderFrameContent
import de.felixlf.gradingscale2.features.classes.render.ClassesRenderScreen
import de.felixlf.gradingscale2.features.classes.render.classesDesktopRenderScreens
import de.felixlf.gradingscale2.features.classes.render.classesPhoneRenderScreens
import de.felixlf.gradingscale2.features.classes.render.classesStudentsRenderScreens
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Issue #46 evidence: the Classes boards (50–59 phone, 61/64/65/69 desktop) in light and dark, at 320 dp × 200 %, 130 %,
 * and the 840 dp desktop window, plus extra states. Opt-in: without `PREVIEW_OUTPUT_DIR` it renders nothing.
 */
class ClassesPreviewRenderTest {

    @Test
    fun renderMatrix() {
        val screens = classesPhoneRenderScreens() + classesDesktopRenderScreens() + classesStudentsRenderScreens()

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-46") {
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

    private fun ClassesRenderScreen.renderEachVariant(render: (PreviewRenderConfig, @Composable () -> Unit) -> Unit) {
        variants.forEach { variant ->
            val config = PreviewRenderConfig(
                filename = "$name--${variant.tag}.png",
                widthDp = variant.widthDp,
                heightDp = variant.heightDp,
                density = variant.density,
                fontScale = variant.fontScale,
            )
            render(config) { ClassesRenderFrameContent(frame = frame, variant = variant, content = content) }
        }
    }
}
