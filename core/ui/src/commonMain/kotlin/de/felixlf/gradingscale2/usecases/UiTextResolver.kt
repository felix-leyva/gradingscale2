package de.felixlf.gradingscale2.usecases

import de.felixlf.gradingscale2.entities.uimodel.UiText

/** Seam between snackbar logic and resource loading: compose resources cannot be loaded in commonTest. */
internal fun interface UiTextResolver {
    suspend fun resolve(text: UiText): String
}
