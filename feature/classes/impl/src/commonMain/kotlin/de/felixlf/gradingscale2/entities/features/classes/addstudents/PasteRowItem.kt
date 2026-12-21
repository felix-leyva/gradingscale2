package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** [index] = the line's position in StudentNameParser output: the row key (a paste may hold a name twice). */
internal data class PasteRowItem(val index: Int, val name: String, val status: PasteRowStatus)
