package de.felixlf.gradingscale2.entities.features.list.upsertgradedialog

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.util.toLocaleDoubleOrNull
import de.felixlf.gradingscale2.utils.fractionToPercentText

/** Keeps every decimal a teacher would type while dropping the binary noise of ×100 (0.57 reads "57"). */
private const val PERCENT_INPUT_DECIMALS = 10

/** What the percentage field shows for a stored grade. */
internal fun Grade.percentageInputText(): String = percentage.fractionToPercentText(decimals = PERCENT_INPUT_DECIMALS)

/**
 * The fraction typed into the percentage field. While the field still reads as [prefilledGrade]'s text, the stored
 * fraction is kept, because the text cannot carry every bit of a value such as 1/3.
 */
internal fun String.toFraction(prefilledGrade: Grade?): Double? =
    if (prefilledGrade != null && replace(',', '.') == prefilledGrade.percentageInputText()) {
        prefilledGrade.percentage
    } else {
        toLocaleDoubleOrNull()?.div(100)
    }
