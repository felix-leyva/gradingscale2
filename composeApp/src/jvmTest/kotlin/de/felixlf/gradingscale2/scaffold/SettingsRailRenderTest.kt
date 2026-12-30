package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.navigation.AppNavControllerImpl
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ListTopBar
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import org.jetbrains.compose.resources.stringResource
import java.util.Locale
import kotlin.test.Test

/** The gear of a build without accounts, in the rail and in the title of a list (#396); renders only when PREVIEW_OUTPUT_DIR is set. */
class SettingsRailRenderTest {
    private data class Render(
        val widthDp: Int,
        val heightDp: Int,
        val language: String = "en",
        val dark: Boolean = false,
        val fontScale: Float = 1f,
    ) {
        val name = listOf("suite", "${widthDp}x$heightDp", language, "${(fontScale * 100).toInt()}", if (dark) "dark" else "light")
            .joinToString(separator = "-", postfix = ".png")
    }

    private val renders = listOf(
        Render(1280, 800),
        Render(1280, 800, dark = true),
        Render(1280, 800, language = "es"),
        Render(1280, 800, language = "de"),
        Render(1280, 640),
        Render(1280, 640, fontScale = 2f),
        Render(1280, 560),
        Render(640, 360),
        Render(390, 500, language = "de"),
        Render(390, 500, language = "de", dark = true),
        Render(320, 500, language = "de", fontScale = 2f),
    )

    @Test
    fun renderPreviews() {
        val before = Locale.getDefault()
        try {
            ComposePreviewRenderer.renderIfEnabled(subdir = "issue-396") {
                renders.forEach { render ->
                    Locale.setDefault(Locale.forLanguageTag(render.language))
                    val density = if (render.widthDp < 600) 1.5f else 1f
                    render(PreviewRenderConfig(render.name, render.widthDp, render.heightDp, density, render.fontScale)) {
                        Suite(render.dark)
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Suite(dark: Boolean) = AppTheme(darkTheme = dark) {
        val place = AppNavState.Start.copy(tab = Destinations.RubricsAndClasses, part = RubricPart.Evaluations)
        AppNavigationSuite(remember { AppNavControllerImpl(place) }) {
            Box(Modifier.fillMaxSize()) {
                ListTopBar(stringResource(RubricPart.Evaluations.label), AdaptiveLayout.Phone) {
                    CoachMarkHelpButton(CoachMarkScreen.entries.last())
                }
            }
        }
    }
}
