package de.felixlf.gradingscale2.entities.settings

/** The one place that turns settings into rules: a new option is a strategy and a line here, and no calculator changes. */
object CalculationStrategies {
    /** The two decimals that the calculators show. */
    private const val SHOWN_DECIMALS = 2

    /** For the moment before the setting is read. */
    val default: ChosenGradeStrategy = chosenGrade(CalculationSettings())

    fun chosenGrade(settings: CalculationSettings): ChosenGradeStrategy = when (settings.chosenGrade) {
        ChosenGradePercentage.Lowest -> LowestPercentage
        ChosenGradePercentage.Middle -> MiddlePercentage
        ChosenGradePercentage.Highest -> HighestPercentage(SHOWN_DECIMALS)
    }
}
