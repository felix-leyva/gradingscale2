package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** The mark alone, for the pull request (#351): both themes, a small phone with huge text, and beside a rail. */
class CoachMarkPreviewRenderTest {
    private data class Render(
        val name: String,
        val widthDp: Int,
        val heightDp: Int,
        val cutOut: Rect,
        val step: Int,
        val fontScale: Float = 1f,
        val isDark: Boolean = false,
    )

    private val renders = listOf(
        Render("phone-light", widthDp = 400, heightDp = 640, cutOut = Rect(12f, 12f, 250f, 80f), step = 0),
        Render("phone-dark", widthDp = 400, heightDp = 640, cutOut = Rect(12f, 90f, 388f, 160f), step = 1, isDark = true),
        Render("phone-last", widthDp = 400, heightDp = 640, cutOut = Rect(0f, 560f, 400f, 640f), step = 2),
        Render("small-phone-200", widthDp = 320, heightDp = 480, cutOut = Rect(12f, 90f, 308f, 160f), step = 1, fontScale = 2f),
        Render("rail-dark", widthDp = 800, heightDp = 480, cutOut = Rect(0f, 0f, 80f, 480f), step = 2, isDark = true),
    )

    @Test
    fun renderMarks() {
        val files = ComposePreviewRenderer.renderIfEnabled(subdir = "issue-351") {
            renders.forEach { item ->
                val config = PreviewRenderConfig("coach-mark-${item.name}.png", item.widthDp, item.heightDp, density = 1f, item.fontScale)
                render(config) { MarkOnEmptyScreen(item) }
            }
        }
        assertEquals(if (PreviewOutputResolver.resolve() == null) 0 else renders.size, files.size)
    }

    @Composable
    private fun MarkOnEmptyScreen(item: Render) = AppTheme(darkTheme = item.isDark) {
        val marks = coachMarksOf(CoachMarkScreen.GradeScaleList)
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            CoachMarkOverlay(cutOut = { item.cutOut }) {
                CoachMarkBubble(stringResource(marks[item.step].text), item.step, marks.size, onNext = {}, onClose = {})
            }
        }
    }
}
