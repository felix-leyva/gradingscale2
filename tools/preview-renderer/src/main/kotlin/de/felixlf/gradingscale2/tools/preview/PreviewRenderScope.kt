package de.felixlf.gradingscale2.tools.preview

import androidx.compose.runtime.Composable
import java.io.File

/**
 * Receiver scope for [ComposePreviewRenderer.renderIfEnabled] that collects every rendered PNG file.
 */
class PreviewRenderScope internal constructor(
    private val outputDir: File,
) {
    private val rendered = mutableListOf<File>()

    /** Renders [content] using [formFactor] dimensions to [filename] inside the resolved directory. */
    fun render(
        filename: String,
        formFactor: PreviewFormFactor,
        warmupFrames: Int = 40,
        frameStepMillis: Long = 40L,
        framePauseMillis: Long = 30L,
        content: @Composable () -> Unit,
    ): File = render(
        config = PreviewRenderConfig.forFormFactor(
            filename = filename,
            formFactor = formFactor,
            warmupFrames = warmupFrames,
            frameStepMillis = frameStepMillis,
            framePauseMillis = framePauseMillis,
        ),
        content = content,
    )

    /** Renders [content] using explicit [config] settings to [PreviewRenderConfig.filename]. */
    fun render(
        config: PreviewRenderConfig,
        content: @Composable () -> Unit,
    ): File {
        val outputFile = File(outputDir, config.filename)
        return ComposePreviewRenderer.renderToPng(outputFile, config, content).also(rendered::add)
    }

    internal fun snapshot(): List<File> = rendered.toList()
}
