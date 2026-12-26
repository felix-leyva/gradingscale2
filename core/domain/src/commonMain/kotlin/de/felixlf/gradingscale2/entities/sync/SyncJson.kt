package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.Json

/** Writes every field, also empty ones, so that no old value survives on the server; reads past unknown ones. */
internal val syncJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = true
}
