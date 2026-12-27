package de.felixlf.gradingscale2.anonymous

import kotlinx.serialization.Serializable

/** What `session.bin` holds; never an ID token. Not a data class, so the token stays out of toString(). */
@Serializable
internal class StoredAnonymousSession(
    val uid: String,
    val refreshToken: String,
)
