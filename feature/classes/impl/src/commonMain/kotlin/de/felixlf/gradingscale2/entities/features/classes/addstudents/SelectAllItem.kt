package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** "Select all from Spanish club (3)": checked once every visible candidate is picked. */
internal data class SelectAllItem(val className: String, val count: Int, val isChecked: Boolean)
