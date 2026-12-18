package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.util.stringWithDecimals

/**
 * Formats a 0.0..1.0 share as a percent number with one decimal and trailing zeros removed (18, 12.5, 10.9),
 * because sub shares such as 50 × 25 / 100 are not whole numbers (OQ-7). The "%" sign comes from the string
 * resource so it is joined to the number with a non-breaking space.
 */
internal fun formatSharePercent(shareOfTotal: Double): String = (shareOfTotal * PERCENT).stringWithDecimals(decimals = 1)

private const val PERCENT = 100.0
