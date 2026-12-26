package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.Json

/**
 * Writes every field, also empty ones, so that no old value survives on the server; reads past unknown ones.
 * NaN and infinity pass, so that [ContentHash] can hash a row before it is validated; [SyncItemValidator] refuses them.
 */
internal val syncJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = true
    allowSpecialFloatingPointValues = true
}
