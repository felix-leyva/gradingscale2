package de.felixlf.gradingscale2.entities.settings

/** The one place that turns settings into rules: a new option is a strategy and a line here, and no calculator changes. */
object CalculationStrategies {
    /** For the moment before the setting is read. */
    val default: ChosenGradeStrategy = chosenGrade(CalculationSettings())

    fun chosenGrade(settings: CalculationSettings): ChosenGradeStrategy = when (settings.chosenGrade) {
        ChosenGradePercentage.Lowest -> LowestPercentage
        ChosenGradePercentage.Middle -> MiddlePercentage
        ChosenGradePercentage.Highest -> HighestPercentage(settings.decimals.count)
    }

    /** For the moment before the setting is read. */
    val defaultRounding: ResultRounding = resultRounding(CalculationSettings())

    /** Always two decimals, so that the sum in "See calculation" can be checked. */
    val calculationSheet: ResultRounding = RoundTo(ShownDecimals.Two.count)

    fun resultRounding(settings: CalculationSettings): ResultRounding = RoundTo(settings.decimals.count)
}
