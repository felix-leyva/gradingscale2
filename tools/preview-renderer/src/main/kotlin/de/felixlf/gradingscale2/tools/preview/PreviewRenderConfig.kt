package de.felixlf.gradingscale2.tools.preview

import kotlin.math.roundToInt

/**
 * Immutable rendering parameters for a single headless Compose screenshot.
 * Pixel dimensions are computed once as stored properties to avoid drift between scene creation and assertions.
 * [fontScale] is part of a render so 130 % / 200 % checks are reproducible headlessly; the JVM applies it
 * linearly, which is stricter than Android 14's non-linear scaling, so a pass here implies a pass on device.
 */
data class PreviewRenderConfig(
    val filename: String,
    val widthDp: Int,
    val heightDp: Int,
    val density: Float,
    val fontScale: Float = 1f,
    val warmupFrames: Int = 40,
    val frameStepMillis: Long = 40L,
    val framePauseMillis: Long = 30L,
) {
    init {
        require(filename.isNotBlank()) { "Preview filename must not be blank." }
        require(widthDp > 0) { "Preview widthDp must be positive, was $widthDp." }
        require(heightDp > 0) { "Preview heightDp must be positive, was $heightDp." }
        require(density.isFinite() && density > 0f) { "Preview density must be finite and positive, was $density." }
        require(fontScale.isFinite() && fontScale > 0f) { "Preview fontScale must be finite and positive, was $fontScale." }
        require(warmupFrames >= 0) { "Preview warmupFrames must be non-negative, was $warmupFrames." }
        require(frameStepMillis >= 0L) { "Preview frameStepMillis must be non-negative, was $frameStepMillis." }
        require(framePauseMillis >= 0L) { "Preview framePauseMillis must be non-negative, was $framePauseMillis." }
    }

    val widthPx: Int = (widthDp * density).roundToInt()
    val heightPx: Int = (heightDp * density).roundToInt()

    companion object {
        /** Builds a config sized from [formFactor] with optional frame-timing overrides. */
        fun forFormFactor(
            filename: String,
            formFactor: PreviewFormFactor,
            warmupFrames: Int = 40,
            frameStepMillis: Long = 40L,
            framePauseMillis: Long = 30L,
        ): PreviewRenderConfig = PreviewRenderConfig(
            filename = filename,
            widthDp = formFactor.widthDp,
            heightDp = formFactor.heightDp,
            density = formFactor.density,
            warmupFrames = warmupFrames,
            frameStepMillis = frameStepMillis,
            framePauseMillis = framePauseMillis,
        )
    }
}
