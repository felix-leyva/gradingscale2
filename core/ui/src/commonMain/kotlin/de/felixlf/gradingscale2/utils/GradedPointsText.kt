package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/**
 * Points shown next to a grade: two decimals, half up, unless that text would earn another grade than [points] do.
 * Then it is cut (80.999 of 100 below an 81 % threshold reads "80.99", not "81") or rounded up (the minimum of a
 * threshold at a third of 10 reads "3.34"), and only if every two-decimal form misleads are further decimals shown.
 * A grade's own minimum of 7.035 points reads "7.04", which earns it when typed back; cutting every value would show
 * "7.03", which does not.
 */
fun GradeScale.gradedPointsText(points: Double, totalPoints: Double): String {
    fun gradeOf(value: Double): String? = gradeByPercentageOrNull(value / totalPoints)?.uuid

    val grade = gradeOf(points)
    return (SHOWN_DECIMALS..MAX_DECIMALS)
        .asSequence()
        .flatMap { decimals ->
            sequenceOf(points.stringWithDecimals(decimals), points.cutToText(decimals), points.raisedToText(decimals))
        }
        .firstOrNull { gradeOf(it.toDouble()) == grade }
        ?: points.stringWithDecimals(MAX_DECIMALS)
}

private fun Double.cutToText(decimals: Int): String {
    val factor = 10.0.pow(decimals)
    return (floor(this * factor + LAST_BIT_NOISE) / factor).stringWithDecimals(decimals)
}

private fun Double.raisedToText(decimals: Int): String {
    val factor = 10.0.pow(decimals)
    return (ceil(this * factor - LAST_BIT_NOISE) / factor).stringWithDecimals(decimals)
}

private const val SHOWN_DECIMALS = 2
private const val MAX_DECIMALS = 6

/** `8.1 * 100` is `809.9999999999999`: without this the cut would read "8.09". */
private const val LAST_BIT_NOISE = 1e-7
