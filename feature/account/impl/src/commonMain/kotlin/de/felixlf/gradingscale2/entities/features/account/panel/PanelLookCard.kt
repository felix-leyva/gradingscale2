package de.felixlf.gradingscale2.entities.features.account.panel

/**
 * The amber card which leads to "What sync changed". [saysSynced] only while everything else is synced and the server
 * refused none of the rows. [isAboutOtherDevice]: every line is about something which another device and this one changed.
 */
internal data class PanelLookCard(val count: Int, val saysSynced: Boolean, val isAboutOtherDevice: Boolean)
