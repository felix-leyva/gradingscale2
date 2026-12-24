package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Issue #46 OQ-7 evidence: the real phone bottom bar (selected label only, shrink-to-fit) with every destination
 * and part selected, at 320, 360 and 411 dp and 100–200 % font scale in light, plus 320 dp at every scale in dark.
 * Opt-in like every render test: without `PREVIEW_OUTPUT_DIR` it renders nothing.
 */
class AppNavigationSuiteRenderTest {

    private class BarRender(val place: AppNavState, val darkTheme: Boolean, val config: PreviewRenderConfig)

    @Test
    fun renderPhoneBar() {
        val light = listOf(320, 360, 411).flatMap { widthDp -> barRenders(widthDp, darkTheme = false) }
        val renders = light + barRenders(widthDp = 320, darkTheme = true)

        val renderedFiles = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-46-navbar") {
            renders.forEach { render ->
                render(render.config) {
                    AppTheme(darkTheme = render.darkTheme) {
                        val controller = remember { AppNavControllerImpl(render.place) }
                        AppNavigationSuite(controller) {
                            Box(Modifier.fillMaxSize()) { Text("content") }
                        }
                    }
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

    private fun barRenders(widthDp: Int, darkTheme: Boolean): List<BarRender> = places.flatMap { place ->
        FONT_SCALES.map { fontScale ->
            val theme = if (darkTheme) "dark" else "light"
            BarRender(
                place = place,
                darkTheme = darkTheme,
                config = PreviewRenderConfig(
                    filename = "navbar-${nameOf(place)}-${widthDp}dp-${(fontScale * 100).roundToInt()}-$theme.png",
                    widthDp = widthDp,
                    heightDp = BAR_RENDER_HEIGHT_DP,
                    density = 1.5f,
                    fontScale = fontScale,
                ),
            )
        }
    }

    /** Every tab, and every part of the one that has some. */
    private val places: List<AppNavState> = Destinations.entries.flatMap { tab ->
        val parts = if (tab == Destinations.RubricsAndClasses) RubricPart.entries else listOf(AppNavState.Start.part)
        parts.map { AppNavState.Start.copy(tab = tab, part = it) }
    }

    private fun nameOf(place: AppNavState): String = if (place.tab == Destinations.RubricsAndClasses) place.part.name else place.tab.name

    private companion object {
        val FONT_SCALES = listOf(1f, 1.3f, 1.5f, 1.8f, 2f)

        /** A phone-height window: below 480 dp height the suite shows the rail instead of the bottom bar. */
        const val BAR_RENDER_HEIGHT_DP = 700
    }
}
