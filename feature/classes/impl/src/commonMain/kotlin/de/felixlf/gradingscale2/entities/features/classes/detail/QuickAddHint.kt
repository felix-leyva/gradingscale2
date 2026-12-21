package de.felixlf.gradingscale2.entities.features.classes.detail

/** Derived from StudentNameMatcher.enterAction, so the hint always says what Enter will do. */
internal sealed interface QuickAddHint {
    data object Idle : QuickAddHint

    data class AlreadyInClass(val className: String) : QuickAddHint

    data class AddsExisting(val studentName: String) : QuickAddHint

    data object AddsNew : QuickAddHint
}
