package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/**
 * Grading one student at a time. Layout-free on purpose: #23 (desktop) drives the same UIModel with ChooseLevel /
 * ClearGrade from its grid and simply never sends the phone-only sheet commands (Level sheet, exact percentage).
 */
internal interface GradeStudentUIModel : UIModel<GradeStudentUIState, GradeStudentCommand>
