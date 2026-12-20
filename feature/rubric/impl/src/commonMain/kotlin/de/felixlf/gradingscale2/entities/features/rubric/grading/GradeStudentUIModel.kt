package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/** The grading destination (#21 placeholder, OQ-7 A); #22/#23 extend it with the real grading state. */
internal interface GradeStudentUIModel : UIModel<GradeStudentUIState, GradeStudentCommand>
