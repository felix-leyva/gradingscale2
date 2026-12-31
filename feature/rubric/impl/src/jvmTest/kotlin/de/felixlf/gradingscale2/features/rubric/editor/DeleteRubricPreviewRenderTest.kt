package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.tools.preview.PreviewRenderScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.test.Test

private const val SUBDIR = "issue-399"
private const val PHONE_DENSITY = 2f

/** PNGs of "Delete rubric" (#399): the title with "⋮", the row, both windows. Renders only when PREVIEW_OUTPUT_DIR is set. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeleteRubricPreviewRenderTest {
    private val themes = mapOf("light" to false, "dark" to true)

    @Test
    fun renderEditor() {
        ComposePreviewRenderer.renderIfEnabled(SUBDIR) {
            themes.forEach { (theme, dark) ->
                render(PreviewRenderConfig("editor-phone-390-$theme.png", widthDp = 390, heightDp = 640, density = 1.5f)) {
                    Editor(CriteriaTreeLayout.Phone, dark)
                }
                render(PreviewRenderConfig("editor-desktop-1152-$theme.png", widthDp = 1152, heightDp = 640, density = 1f)) {
                    Editor(CriteriaTreeLayout.Desktop, dark)
                }
                val small = "editor-phone-320-200-$theme.png"
                render(PreviewRenderConfig(small, widthDp = 320, heightDp = 640, density = 1.5f, fontScale = 2f)) {
                    Editor(CriteriaTreeLayout.Phone, dark)
                }
                render(PreviewRenderConfig("menu-row-$theme.png", widthDp = 200, heightDp = 64, density = 1.5f)) {
                    AppTheme(darkTheme = dark) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer) { EditorMoreMenuItems(onDeleteRubric = {}) }
                    }
                }
            }
        }
    }

    @Test
    fun renderWindows() {
        ComposePreviewRenderer.renderIfEnabled(SUBDIR) {
            themes.forEach { (theme, dark) ->
                mapOf("question" to 0, "information-1" to 1, "information-3" to 3).forEach { (name, count) ->
                    renderWindow("$name-phone-390-$theme", CriteriaTreeLayout.Phone, widthDp = 390, count, dark)
                    renderWindow("$name-desktop-440-$theme", CriteriaTreeLayout.Desktop, widthDp = 440, count, dark)
                }
            }
            listOf("de", "es").forEach { language ->
                inLanguage(language) {
                    renderWindow("information-3-phone-320-$language", CriteriaTreeLayout.Phone, widthDp = 320, count = 3)
                    val large = "information-3-phone-320-200-$language"
                    renderWindow(large, CriteriaTreeLayout.Phone, widthDp = 320, count = 3, fontScale = 2f)
                }
            }
        }
    }

    /** The running screen with its real menu, sheet and dialog, which [ComposePreviewRenderer] cannot open. */
    @Test
    fun renderOpenWindowsInSpanish() {
        val target = PreviewOutputResolver.resolve()?.let { File(it, SUBDIR) } ?: return
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            inLanguage("es") {
                capture(File(target, "screen-phone-menu-es.png"), evaluationCount = 0) { openMoreMenu(MORE_ES) }
                capture(File(target, "screen-phone-question-es.png"), evaluationCount = 0) { openWindow() }
                capture(File(target, "screen-phone-information-1-es.png"), evaluationCount = 1) { openWindow() }
                capture(File(target, "screen-phone-information-3-es.png"), evaluationCount = 3) { openWindow() }
                capture(File(target, "screen-desktop-menu-es.png"), evaluationCount = 0, DESKTOP) { openMoreMenu(MORE_ES) }
                capture(File(target, "screen-desktop-information-3-es.png"), evaluationCount = 3, DESKTOP) { openWindow() }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun SkikoComposeUiTest.openWindow() {
        openMoreMenu(MORE_ES)
        tapDeleteRubric("Eliminar rúbrica")
    }

    private fun capture(
        file: File,
        evaluationCount: Int,
        window: WindowSize = PHONE,
        open: SkikoComposeUiTest.() -> Unit,
    ) = SkikoComposeUiTest(
        width = (window.widthDp * window.density).toInt(),
        height = (window.heightDp * window.density).toInt(),
        density = Density(window.density),
    ).runTest {
        val state = EditRubricPreviewData.state(name = "Examen oral").copy(usage = usage(evaluationCount))
        setContent { DeleteRubricTestScreen(FakeEditRubricUIModel(state)) }
        waitForIdle()
        open()
        file.parentFile.mkdirs()
        ImageIO.write(captureToImage().toAwtImage(), "png", file)
    }

    private fun PreviewRenderScope.renderWindow(
        name: String,
        layout: CriteriaTreeLayout,
        widthDp: Int,
        count: Int,
        dark: Boolean = false,
        fontScale: Float = 1f,
    ) {
        // As high as the sheet may be on a small phone; the longer text scrolls.
        val heightDp = if (fontScale > 1f) 756 else 340
        render(PreviewRenderConfig("$name.png", widthDp, heightDp, density = 1.5f, fontScale = fontScale)) {
            WindowBody(layout, count, dark)
        }
    }

    @Composable
    private fun WindowBody(layout: CriteriaTreeLayout, count: Int, dark: Boolean) {
        AppTheme(darkTheme = dark) {
            // The colours that sheet and dialog give it.
            val colorScheme = MaterialTheme.colorScheme
            val color = if (layout == CriteriaTreeLayout.Phone) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerHigh
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    Surface(color = color) {
                        DeleteRubricContent("Oral exam, year 9", count, layout, isConfirmEnabled = true, onConfirm = {}, onDismiss = {})
                    }
                }
            }
        }
    }

    @Composable
    private fun Editor(layout: CriteriaTreeLayout, dark: Boolean) = AppTheme(darkTheme = dark) {
        val state = EditRubricPreviewData.state()
        EditRubricContent(
            uiState = state,
            layout = layout,
            isDescriptorMode = false,
            isEditingDescriptors = false,
            openCriterionId = null,
            isScalePickerOpen = false,
            canUseForEvaluation = state.canUseForEvaluation,
            callbacks = EditRubricCallbacks(),
            snackbarHostState = remember { SnackbarHostState() },
            treeState = remember { CriteriaTreeState() },
        )
    }

    private fun inLanguage(language: String, block: () -> Unit) {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag(language))
            block()
        } finally {
            Locale.setDefault(before)
        }
    }

    private class WindowSize(val widthDp: Int, val heightDp: Int, val density: Float)

    private companion object {
        const val MORE_ES = "Más opciones"
        val PHONE = WindowSize(widthDp = 390, heightDp = 844, density = PHONE_DENSITY)
        val DESKTOP = WindowSize(widthDp = 1152, heightDp = 700, density = 1f)

        fun usage(evaluationCount: Int) =
            RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = evaluationCount)
    }
}
