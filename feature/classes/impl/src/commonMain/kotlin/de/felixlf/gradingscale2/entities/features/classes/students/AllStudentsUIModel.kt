package de.felixlf.gradingscale2.entities.features.classes.students

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/**
 * All students and the open student (phone route and desktop pane). No UIEvents: the sheet / panel and the delete
 * confirmation are continuous state, which also survives rotation.
 */
internal interface AllStudentsUIModel : UIModel<AllStudentsUIState, AllStudentsCommand>
