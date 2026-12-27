package de.felixlf.gradingscale2.entities.sharing

/**
 * Whether this build offers sharing: the release switch ([de.felixlf.gradingscale2.entities.release.AccountFeatures]) is
 * on and it knows a server for shared items. Screens show nothing about sharing otherwise; [SharedCatalog] then only
 * answers [SharingError.Disabled].
 */
data class SharingAvailability(val isAvailable: Boolean)
