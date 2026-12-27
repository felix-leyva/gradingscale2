package de.felixlf.gradingscale2.feature.importer.api

import kotlinx.serialization.Serializable

/**
 * Where the teacher is in Import. Owned by the router, because the tab is dropped when it is left. A null [country] is
 * "not chosen yet", then the screen takes the one of the device.
 */
@Serializable
data class ImportPlace(val part: ImportPart, val country: String?)
