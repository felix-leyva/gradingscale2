package de.felixlf.gradingscale2.scaffold

import kotlin.math.floor

/** How far the selected label's size steps down per try when its widest word does not fit yet. */
internal const val LABEL_SIZE_STEP_SP = 0.5f

/**
 * The selected bar label's font size in sp: the largest size from [scaledSp] (the theme size, scaled by the user's font
 * scale) down to [floorSp] (the unscaled theme size) at which the label's widest word, as measured by [widestWordPx],
 * fits [maxWidthPx], so the label only ever wraps between words. It starts from the linear estimate (on a [stepSp] grid)
 * and steps down by [stepSp]. Null when the word is too wide even at [floorSp]: the item then shows no label (its description stays).
 */
internal fun selectedLabelFontSize(
    scaledSp: Float,
    floorSp: Float,
    maxWidthPx: Int,
    stepSp: Float = LABEL_SIZE_STEP_SP,
    widestWordPx: (sizeSp: Float) -> Int,
): Float? {
    val minSp = minOf(floorSp, scaledSp)
    val scaledWidthPx = widestWordPx(scaledSp)
    if (scaledWidthPx <= maxWidthPx) return scaledSp
    // The linear estimate, snapped down to the step grid so sizes stay round (17.5 sp, not 17.95 sp).
    var size = (floor(scaledSp * maxWidthPx / scaledWidthPx / stepSp) * stepSp).coerceIn(minSp, scaledSp)
    while (widestWordPx(size) > maxWidthPx) {
        if (size <= minSp) return null
        size = maxOf(minSp, size - stepSp)
    }
    return size
}
