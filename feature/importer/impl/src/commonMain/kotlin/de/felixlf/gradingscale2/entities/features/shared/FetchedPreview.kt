package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedContent

/** A preview with the [content] it was made from, which says what an import would do. */
internal data class FetchedPreview(
    val state: SharedPreviewState,
    val content: SharedContent? = null,
)
