package de.felixlf.gradingscale2.entities.models

/**
 * One grade of the exam table. The points are texts already, so that the preview, the file and the clipboard cannot round
 * them differently. A percentage is a threshold of the scale and keeps its own format.
 */
data class ExamTableRow(
    val gradeName: String,
    val minPointsText: String,
    val maxPointsText: String,
    val minPercentage: Double,
    val maxPercentage: Double,
)
