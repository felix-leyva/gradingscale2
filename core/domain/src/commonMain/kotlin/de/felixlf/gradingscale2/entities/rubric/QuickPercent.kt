package de.felixlf.gradingscale2.entities.rubric

/** The two values a level never gives, because a level counts as its midpoint. One type, so all screens agree on "is it 100?". */
enum class QuickPercent(val fraction: Double) {
    Full(1.0),
    Zero(0.0),
    ;

    companion object {
        /**
         * [Full] when [RubricCalculator.gradedPercentage] reaches 1.0, because the text beside it then reads "100";
         * [Zero] only for exactly 0. Null for all else, NaN and values outside `0.0..1.0` included.
         */
        fun of(fraction: Double): QuickPercent? = when {
            fraction == Zero.fraction -> Zero
            fraction <= Full.fraction && RubricCalculator.gradedPercentage(fraction) >= Full.fraction -> Full
            else -> null
        }
    }
}
