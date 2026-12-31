package de.felixlf.gradingscale2.entities.settings

import de.felixlf.gradingscale2.entities.models.GradeScale

/** How a number beside a grade is written. It changes the text only: the grade comes from the exact value. */
interface ResultRounding {
    /** The chosen decimals, for a limit that lies on their grid: the end of a grade's range. A text can have more. */
    val decimals: Int

    /** For a result of [gradeScale] as a 0.0..1.0 fraction, without "%". Null = no grade beside it: only rounded. */
    fun percentText(percentage: Double, gradeScale: GradeScale?): String

    /** [totalPoints] is the total the points count of, which can differ from the one of the scale. */
    fun pointsText(points: Double, totalPoints: Double, gradeScale: GradeScale?): String

    /** For the points a grade starts at: never less than [points], because fewer would not be enough. */
    fun neededPointsText(points: Double, totalPoints: Double, gradeScale: GradeScale?): String
}
