package de.felixlf.gradingscale2.entities.sharing

/**
 * Whether this build knows a server for shared items. Screens show nothing about sharing while it does not, so that a
 * build without one behaves as before; [SharedCatalog] then only answers [SharingError.Disabled].
 */
data class SharingAvailability(val isAvailable: Boolean)
