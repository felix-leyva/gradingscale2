package de.felixlf.gradingscale2.uicomponents.coachmark

/** What a help mark points at. The elements say it of themselves with [coachMarkAnchor]; several may share one target. */
enum class CoachMarkTarget {
    GradeScaleSelector,
    GradeScaleTotalPoints,
    MainNavigation,
    CalculatorTotalPoints,
    CalculatorInputs,
    CalculatorQuickAdjust,
    WeightedGradeScale,
    WeightedAddGrade,
    WeightedResult,
    RubricParts,
    NewEvaluation,
    NewRubric,
    NewClass,
    AllStudents,
    ImportCountry,
    ImportList,
}
