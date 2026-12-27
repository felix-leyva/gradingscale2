package de.felixlf.gradingscale2.export

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.export.ownbutton.rememberExportButtonSlots
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.scaffold.AppNavigationSuite
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import kotlin.test.Test

/** PNGs of the own button of a build without accounts; renders only when PREVIEW_OUTPUT_DIR is set. */
class OwnExportButtonRenderTest {
    private class Window(val name: String, val widthDp: Int, val heightDp: Int, val fontScale: Float = 1f)

    private val windows = listOf(
        Window("title-phone", 390, 640),
        Window("title-320-font200", 320, 640, fontScale = 2f),
        Window("rail-label", 1280, 800),
        Window("rail-label-640-font200", 1280, 640, fontScale = 2f),
        Window("rail-narrow", 640, 360),
    )

    @Test
    fun renderOwnButton() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "own-button") {
            windows.forEach { window ->
                listOf(false, true).forEach { dark ->
                    val config = PreviewRenderConfig(
                        filename = "${window.name}-${if (dark) "dark" else "light"}.png",
                        widthDp = window.widthDp,
                        heightDp = window.heightDp,
                        density = 1.5f,
                        fontScale = window.fontScale,
                    )
                    render(config) { App(window, dark) }
                }
            }
        }
    }

    @Composable
    private fun App(window: Window, dark: Boolean) = AppTheme(darkTheme = dark) {
        val controller = remember {
            AppNavControllerImpl(AppNavState.Start.copy(tab = Destinations.RubricsAndClasses, part = RubricPart.entries.first()))
        }
        AppNavigationSuite(controller, account = rememberExportButtonSlots(openExport = {})) {
            Box(Modifier.fillMaxSize()) {
                ListTopBar("Evaluations", if (window.widthDp >= 840) AdaptiveLayout.Desktop else AdaptiveLayout.Phone)
            }
        }
    }
}
