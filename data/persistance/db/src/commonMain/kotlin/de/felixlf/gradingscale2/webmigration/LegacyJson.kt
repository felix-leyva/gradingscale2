package de.felixlf.gradingscale2.webmigration

import kotlinx.serialization.json.Json

internal object LegacyJson {
    /**
     * Reads what the web app's stores read (StorageConfig.defaultJson). Special floating point values are allowed on top:
     * its rubric store wrote damaged criterion grades as `NaN` or `Infinity`, and elsewhere such a value costs one item
     * and not the whole document.
     */
    val format = Json {
        ignoreUnknownKeys = true
        isLenient = true
        allowSpecialFloatingPointValues = true
    }
}
