package de.felixlf.gradingscale2.features.rubric.components.weights

/**
 * Radii and stroke geometry in px scaled from the `240×240` reference viewBox (`r = 86`, track
 * `surfaceContainerHighest` stroke `40`, normal slice `40`, focused slice `48`; handle circle stroke `3`).
 * Shared identically between Canvas drawing and pointer hit-testing so drag targets never drift
 * from rendered divider handles.
 */
internal data class WeightsDonutGeometry(
    val holeRadius: Float,
    val outerRadius: Float,
    val strokeWidth: Float,
    val focusedStrokeWidth: Float,
    val handleRadius: Float,
    val handleStrokeWidth: Float,
) {
    val ringRadius: Float = (holeRadius + outerRadius) / 2f

    companion object {
        private const val VIEWBOX_SIZE = 240f
        private const val VIEWBOX_RING_RADIUS = 86f
        private const val VIEWBOX_STROKE_WIDTH = 40f
        private const val VIEWBOX_FOCUSED_STROKE_WIDTH = 48f
        private const val VIEWBOX_HANDLE_STROKE_WIDTH = 3f
        private const val PHONE_HANDLE_RADIUS = 13f
        private const val DESKTOP_HANDLE_RADIUS = 11f

        fun forSize(
            sizePx: Float,
            isCompact: Boolean,
        ): WeightsDonutGeometry {
            val scale = sizePx / VIEWBOX_SIZE
            val strokeWidth = VIEWBOX_STROKE_WIDTH * scale
            val ringRadius = VIEWBOX_RING_RADIUS * scale
            val handleRadius = (if (isCompact) PHONE_HANDLE_RADIUS else DESKTOP_HANDLE_RADIUS) * scale
            return WeightsDonutGeometry(
                holeRadius = ringRadius - strokeWidth / 2f,
                outerRadius = ringRadius + strokeWidth / 2f,
                strokeWidth = strokeWidth,
                focusedStrokeWidth = VIEWBOX_FOCUSED_STROKE_WIDTH * scale,
                handleRadius = handleRadius,
                handleStrokeWidth = VIEWBOX_HANDLE_STROKE_WIDTH * scale,
            )
        }
    }
}
