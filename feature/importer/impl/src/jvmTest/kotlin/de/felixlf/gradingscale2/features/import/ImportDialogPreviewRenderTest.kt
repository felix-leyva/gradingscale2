package de.felixlf.gradingscale2.features.import

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewFormFactor
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import kotlin.test.Test

/** Renders the import dialog for pull requests. Does nothing unless an output directory is set. */
class ImportDialogPreviewRenderTest {

    @Test
    fun renderPreviews() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "issue-391") {
            val scales = listOf("source" to withSource, "no-source" to withoutSource, "51-grades" to longScale)
            scales.forEach { (name, scale) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    listOf(1f, 2f).forEach { fontScale ->
                        val font = if (fontScale > 1f) "-font200" else ""
                        render(
                            PreviewRenderConfig(
                                filename = "$name-phone-$theme$font.png",
                                widthDp = PreviewFormFactor.Phone.widthDp,
                                heightDp = PreviewFormFactor.Phone.heightDp,
                                density = PreviewFormFactor.Phone.density,
                                fontScale = fontScale,
                            ),
                        ) {
                            AppTheme(darkTheme = dark) {
                                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                    ImportDialog(gradeScale = scale, saveFailed = false, onConfirm = {}, onDismiss = {})
                                }
                            }
                        }
                    }
                }
            }
            render("51-grades-desktop-light.png", PreviewFormFactor.Desktop) {
                AppTheme(darkTheme = false) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        ImportDialog(gradeScale = longScale, saveFailed = false, onConfirm = {}, onDismiss = {})
                    }
                }
            }
        }
    }

    private val withoutSource = GradeScaleDTO(
        country = "Germany",
        gradeScaleName = "Berlin – Grundschule Klasse 4–6",
        grades = listOf("1" to 0.96, "2" to 0.80, "3" to 0.60, "4" to 0.45, "5" to 0.16, "6" to 0.0)
            .map { (name, percentage) -> GradeDTO(name, percentage) },
    )

    private val withSource = withoutSource.copy(
        source = "https://gesetze.berlin.de/bsbe/document/jlr-NNLBE00004902NN00000000148",
        checked = "2026-12-30",
    )

    private val longScale = withSource.copy(
        gradeScaleName = "IHK",
        grades = (0..50).map { GradeDTO("${(10 + it) / 10},${(10 + it) % 10}", (50 - it) / 50.0) },
        source = "https://www.gesetze-im-internet.de/baprorwfprv/anlage_1.html",
    )
}
