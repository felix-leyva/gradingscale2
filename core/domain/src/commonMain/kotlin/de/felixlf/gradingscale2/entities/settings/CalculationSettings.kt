package de.felixlf.gradingscale2.entities.settings

/** What the teacher set for the calculations of this device. Who never chose gets the defaults. */
data class CalculationSettings(
    val chosenGrade: ChosenGradePercentage = ChosenGradePercentage.Lowest,
    val decimals: ShownDecimals = ShownDecimals.Two,
)
