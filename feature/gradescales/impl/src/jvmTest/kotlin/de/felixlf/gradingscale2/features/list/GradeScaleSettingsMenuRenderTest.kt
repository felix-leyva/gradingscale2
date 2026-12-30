package de.felixlf.gradingscale2.features.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.features.list.components.DialogActionsMenu
import de.felixlf.gradingscale2.features.list.components.GradeScaleListHeader
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewOutputResolver
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/** How Grades List leads to the settings (#396); renders only when PREVIEW_OUTPUT_DIR is set. */
@OptIn(ExperimentalComposeUiApi::class)
class GradeScaleSettingsMenuRenderTest {
    /** 390 x 440 dp; the button is 40 dp large at the top end, inside a margin of 16 dp. */
    private val density = 1.5f
    private val button = Offset(x = 390 - 16 - 20f, y = 16 + 20f) * density

    private var frame = 0L

    @Test
    fun renderHeaderWithoutAChosenScale() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-396") {
            listOf(false, true).forEach { dark ->
                val name = "scales-header-none-chosen-390-en-100-${if (dark) "dark" else "light"}.png"
                render(PreviewRenderConfig(name, widthDp = 390, heightDp = 180, density = 1.5f)) { HeaderWithoutAChosenScale(dark) }
            }
            render(PreviewRenderConfig("scales-header-none-chosen-320-en-100-light.png", 320, 180, density = 1.5f)) {
                HeaderWithoutAChosenScale(dark = false)
            }
            render(PreviewRenderConfig("scales-header-none-chosen-320-en-200-light.png", 320, 260, density = 1.5f, fontScale = 2f)) {
                HeaderWithoutAChosenScale(dark = false)
            }
        }
    }

    @Composable
    private fun HeaderWithoutAChosenScale(dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                GradeScaleListHeader(
                    isListPaneVisible = false,
                    gradeScaleItems = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "scale")),
                    selectedGradeScaleId = null,
                    selectedGradeScaleName = "",
                    totalPointsState = TextFieldState("10"),
                    isGridView = false,
                    onToggleViewMode = {},
                    onSelectGradeScaleId = {},
                    onOpenDialog = {},
                    onOpenSettings = {},
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }

    /** Not with the shared renderer: the menu needs a tap. */
    @Test
    fun renderMenu() {
        val folder = PreviewOutputResolver.resolve()?.let { File(it, "issue-396") } ?: return
        folder.mkdirs()
        listOf(false, true).forEach { dark ->
            val scene = ImageComposeScene(width = 585, height = 660, density = Density(density)) { Menu(dark) }
            try {
                scene.settle()
                scene.sendPointerEvent(PointerEventType.Press, button)
                scene.sendPointerEvent(PointerEventType.Release, button)
                scene.settle()
                val png = checkNotNull(scene.render(frame).encodeToData(EncodedImageFormat.PNG))
                File(folder, "scales-menu-390-en-100-${if (dark) "dark" else "light"}.png").writeBytes(png.bytes)
            } finally {
                scene.close()
            }
        }
    }

    /** Texts load on another thread, and the menu opens with an animation. */
    private fun ImageComposeScene.settle() = repeat(30) {
        render(frame)
        Thread.sleep(20)
        frame += 40_000_000L
    }

    @Composable
    private fun Menu(dark: Boolean) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.padding(16.dp)) {
                DialogActionsMenu(gradeScaleId = "scale", modifier = Modifier.align(Alignment.TopEnd), onOpenSettings = {})
            }
        }
    }
}
