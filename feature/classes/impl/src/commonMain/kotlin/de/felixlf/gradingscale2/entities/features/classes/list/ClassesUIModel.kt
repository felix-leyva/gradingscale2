package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** The Classes tab: class cards / left navigation, the desktop selection and New class. */
internal interface ClassesUIModel : UIModelWithEvents<ClassesUIState, ClassesCommand, ClassesUIEvent>
