package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/**
 * Grading one student at a time. Layout-free on purpose, so phone (#22) and desktop (#23) share one state and one
 * writer: the desktop grid sends ChooseLevel / ClearGrade, its header SetAxesSwapped and the student commands
 * (OpenStudentSheet for the menu, SelectStudent, PreviousStudent / NextStudent), and CloseSheet both to toggle the
 * menu and to drop a phone-only sheet when the window widens (OQ-5). It never opens the phone-only sheets (Level
 * sheet, exact percentage).
 */
internal interface GradeStudentUIModel : UIModel<GradeStudentUIState, GradeStudentCommand>
