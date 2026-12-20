package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** The rubric editor (#20): one stored rubric, edited in place and saved continuously through SaveEditedRubricUseCase. */
internal interface EditRubricUIModel : UIModelWithEvents<EditRubricUIState, EditRubricCommand, EditRubricUIEvent>
