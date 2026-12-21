package de.felixlf.gradingscale2.entities.features.classes.addstudents

/** Why Other classes shows no candidate. */
internal sealed interface OtherClassesEmpty {
    /** "No student matches “Ma”." ([query] trimmed). */
    data class NoMatch(val query: String) : OtherClassesEmpty

    /** "Everyone here is already in 9b." */
    data object EveryoneAlreadyIn : OtherClassesEmpty
}
