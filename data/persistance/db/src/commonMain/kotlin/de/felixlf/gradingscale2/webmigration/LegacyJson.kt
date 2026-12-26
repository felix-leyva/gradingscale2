package de.felixlf.gradingscale2.webmigration

import kotlinx.serialization.json.Json

internal object LegacyJson {
    /**
     * Reads what the released web app reads (its StorageConfig.defaultJson). Special floating point values are allowed
     * on top, so that a stored `NaN` costs one item and not the whole document.
     */
    val format = Json {
        ignoreUnknownKeys = true
        isLenient = true
        allowSpecialFloatingPointValues = true
    }
}
