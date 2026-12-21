package de.felixlf.gradingscale2.entities.features.classes.detail

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** One class: name, members, quick add, evaluations and the class actions (phone route and desktop pane). */
internal interface ClassUIModel : UIModelWithEvents<ClassUIState, ClassCommand, ClassUIEvent>
