package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

import de.felixlf.gradingscale2.entities.util.toLocaleDoubleOrNull

private const val FULL_PERCENT = 100.0

/** A partial grade without weight or points would have no share in the average. */
private const val SMALLEST_AMOUNT = 0.01

/*
 * The model and the fields of the dialog both read a text through these: a field has to know which number the state will
 * have, or it takes the answer to its own text for a change from elsewhere and rewrites what is being typed.
 */

/** 0 to 100, or null if [text] is no number. */
internal fun acceptedPercent(text: String): Double? = text.toLocaleDoubleOrNull()?.coerceIn(0.0, FULL_PERCENT)

/** Points or a total, or null if [text] is no number. */
internal fun acceptedAmount(text: String): Double? = text.toLocaleDoubleOrNull()?.coerceAtLeast(SMALLEST_AMOUNT)
