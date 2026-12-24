package de.felixlf.gradingscale2.entities.features.classes.list

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** The list of classes, first screen of the part Classes: class cards / left navigation, the desktop selection and New class. */
internal interface ClassesUIModel : UIModelWithEvents<ClassesUIState, ClassesCommand, ClassesUIEvent>
