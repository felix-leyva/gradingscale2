package de.felixlf.gradingscale2.entities.coachmark

/**
 * The screens that explain their controls with help marks. The names are stored to remember what the teacher has already
 * seen: renaming one would show its marks again.
 */
enum class CoachMarkScreen {
    GradeScaleList,
    GradeScaleCalculator,
    WeightedGradeCalculator,
    Evaluations,
    Rubrics,
    Classes,
    Import,
}
