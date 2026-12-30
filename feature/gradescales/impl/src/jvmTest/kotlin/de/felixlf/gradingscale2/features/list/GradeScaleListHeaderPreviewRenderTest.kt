package de.felixlf.gradingscale2.features.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.features.list.components.GradeScaleListHeader
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

/** The header with its "?" for the pull request (#351). */
class GradeScaleListHeaderPreviewRenderTest {
    /** The width of the card that a window of this width leaves for the header. */
    private data class Window(val widthDp: Int, val cardWidthDp: Int, val isListPaneVisible: Boolean)

    private val windows = listOf(
        Window(widthDp = 320, cardWidthDp = 304, isListPaneVisible = false),
        Window(widthDp = 360, cardWidthDp = 344, isListPaneVisible = false),
        Window(widthDp = 840, cardWidthDp = 442, isListPaneVisible = true),
        Window(widthDp = 1280, cardWidthDp = 900, isListPaneVisible = true),
    )

    @Test
    fun renderPreviews() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-351") {
            windows.forEach { window ->
                listOf(false, true).forEach { dark ->
                    val name = "scales-header-${window.widthDp}-${if (dark) "dark" else "light"}.png"
                    render(PreviewRenderConfig(name, window.cardWidthDp + 16, 180, density = 1f, fontScale = 1f)) {
                        Header(window.isListPaneVisible, dark)
                    }
                }
            }
        }
    }

    @Composable
    private fun Header(isListPaneVisible: Boolean, dark: Boolean) = AppTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(8.dp)) {
            GradeScaleListHeader(
                isListPaneVisible = isListPaneVisible,
                gradeScaleItems = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "1")),
                selectedGradeScaleId = "1",
                selectedGradeScaleName = "Letter grades",
                totalPointsState = TextFieldState("50"),
                isGridView = false,
                onToggleViewMode = {},
                onSelectGradeScaleId = {},
                onOpenDialog = {},
            )
        }
    }
}
