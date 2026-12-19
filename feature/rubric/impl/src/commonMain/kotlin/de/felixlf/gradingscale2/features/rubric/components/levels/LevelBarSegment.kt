package de.felixlf.gradingscale2.features.rubric.components.levels

/** Bar segment, ordered lowest level first (0 % at the left, as in the design). */
internal data class LevelBarSegment(
    val rampIndex: Int,
    val number: Int,
    /** [LevelBounds.width], always > 0: empty levels are not drawn. */
    val widthPercent: Int,
) {
    /** Design: the number is drawn only where it fits, i.e. from [MIN_LABELLED_WIDTH] points. */
    val showsNumber: Boolean = widthPercent >= MIN_LABELLED_WIDTH

    companion object {
        const val MIN_LABELLED_WIDTH: Int = 6
    }
}
