package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

/** The header with its "?" for the pull request (#351). */
class CalculatorHeaderPreviewRenderTest {
    /** The width that a window of this width leaves for the header, inside the screen's 16 dp on each side. */
    private data class Window(val widthDp: Int, val headerWidthDp: Int, val isListPaneVisible: Boolean)

    private val windows = listOf(
        Window(widthDp = 320, headerWidthDp = 288, isListPaneVisible = false),
        Window(widthDp = 360, headerWidthDp = 328, isListPaneVisible = false),
        Window(widthDp = 840, headerWidthDp = 426, isListPaneVisible = true),
        Window(widthDp = 1280, headerWidthDp = 884, isListPaneVisible = true),
    )

    @Test
    fun renderPreviews() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-351") {
            windows.forEach { window ->
                listOf(false, true).forEach { dark ->
                    val name = "calculator-header-${window.widthDp}-${if (dark) "dark" else "light"}.png"
                    render(PreviewRenderConfig(name, window.headerWidthDp + 32, 120, density = 1f, fontScale = 1f)) {
                        Header(window.isListPaneVisible, dark)
                    }
                }
            }
        }
    }

    @Composable
    private fun Header(isListPaneVisible: Boolean, dark: Boolean) = AppTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
            CalculatorHeader(
                isListPaneVisible = isListPaneVisible,
                items = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "1")),
                selectedItemId = "1",
                hasSelectedGradeScale = true,
                onSelectionChange = {},
                onOpenSettings = null,
            )
        }
    }
}
