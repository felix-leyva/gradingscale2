package de.felixlf.gradingscale2.startup

import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The web start-up messages on a phone and a desktop window, light and dark, and on a phone with large text. Opt-in like
 * every render test: without `PREVIEW_OUTPUT_DIR` it renders nothing.
 */
class StartupStatusRenderTest {

    private class StatusRender(val status: StartupStatus, val darkTheme: Boolean, val config: PreviewRenderConfig)

    @Test
    fun renderStartupStatus() {
        val renders = StartupStatus.entries.flatMap { status ->
            listOf(false, true).flatMap { darkTheme ->
                listOf(
                    render(status, darkTheme, "phone", widthDp = 360, heightDp = 640, fontScale = 1f),
                    render(status, darkTheme, "desktop", widthDp = 1280, heightDp = 800, fontScale = 1f),
                )
            } + render(status, darkTheme = false, "phone", widthDp = 320, heightDp = 568, fontScale = 1.3f)
        }

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-96-startup") {
            renders.forEach { render ->
                render(render.config) {
                    AppTheme(darkTheme = render.darkTheme) { StartupStatusContent(render.status) }
                }
            }
        }

        if (PreviewOutputResolver.resolve() != null) {
            assertEquals(renders.size, renderedFiles.size)
            assertTrue(renderedFiles.all { it.exists() && it.length() > 0L })
        } else {
            assertTrue(renderedFiles.isEmpty())
        }
    }

    private fun render(
        status: StartupStatus,
        darkTheme: Boolean,
        device: String,
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
    ) = StatusRender(
        status = status,
        darkTheme = darkTheme,
        config = PreviewRenderConfig(
            filename = "${status.name}-$device-${widthDp}dp-${(fontScale * 100).roundToInt()}-" +
                "${if (darkTheme) "dark" else "light"}.png",
            widthDp = widthDp,
            heightDp = heightDp,
            density = 1.5f,
            fontScale = fontScale,
        ),
    )
}
