package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.GradeScale

/** The grade scale an import ends up with. */
sealed interface CopyScale {
    val scaleId: String

    /** Written by the import, as a copy of [sourceShareId]. */
    data class New(val scale: GradeScale, val sourceShareId: ShareId) : CopyScale {
        override val scaleId: String = scale.id
    }

    /** One the teacher already has; it is not written. */
    data class Reused(override val scaleId: String) : CopyScale
}
