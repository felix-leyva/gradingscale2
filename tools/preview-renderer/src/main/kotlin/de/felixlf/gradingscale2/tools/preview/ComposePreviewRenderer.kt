package de.felixlf.gradingscale2.tools.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Headless Skiko/Compose renderer producing PNG screenshots for PR visual inspection.
 */
object ComposePreviewRenderer {
    private const val NANOS_PER_MILLI = 1_000_000L

    /**
     * Runs [block] only when [PreviewOutputResolver] resolves a target directory;
     * otherwise returns immediately without allocating a Skiko scene.
     */
    fun renderIfEnabled(
        subdir: String = "",
        block: PreviewRenderScope.() -> Unit,
    ): List<File> {
        val baseDir = PreviewOutputResolver.resolve() ?: return emptyList()
        val targetDir = if (subdir.isBlank()) baseDir else File(baseDir, subdir)
        val scope = PreviewRenderScope(targetDir)
        scope.block()
        return scope.snapshot()
    }

    /**
     * Renders [content] to [outputFile] as PNG after stepping through [PreviewRenderConfig.warmupFrames]
     * so sheets, dialogs, and animated transitions settle before capture.
     */
    fun renderToPng(
        outputFile: File,
        config: PreviewRenderConfig,
        content: @Composable () -> Unit,
    ): File {
        val scene = ImageComposeScene(
            width = config.widthPx,
            height = config.heightPx,
            density = Density(density = config.density, fontScale = config.fontScale),
            content = content,
        )
        return try {
            val captureTimestampNanos = advanceWarmupFrames(scene, config)
            val encoded = scene.render(captureTimestampNanos).encodeToData(EncodedImageFormat.PNG)
                ?: error("Failed to encode PNG preview for ${outputFile.path}.")
            outputFile.parentFile?.mkdirs()
            outputFile.writeBytes(encoded.bytes)
            outputFile
        } finally {
            scene.close()
        }
    }

    private fun advanceWarmupFrames(
        scene: ImageComposeScene,
        config: PreviewRenderConfig,
    ): Long {
        var timestampNanos = 0L
        val stepNanos = config.frameStepMillis * NANOS_PER_MILLI
        repeat(config.warmupFrames) {
            scene.render(timestampNanos)
            if (config.framePauseMillis > 0L) {
                Thread.sleep(config.framePauseMillis)
            }
            timestampNanos += stepNanos
        }
        return timestampNanos
    }
}
