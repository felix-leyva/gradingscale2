package de.felixlf.gradingscale2.entities.uimodel

/**
 * Framework-agnostic user text: UIModels hold and emit it without knowing Compose resources, and the UI layer resolves
 * it. Open on purpose (not sealed): each UI framework adds its own resource-backed implementations in its own module.
 */
interface UiText {
    /** Text that needs no localisation, e.g. a stored name, or a test fake's readable value. */
    data class Dynamic(val value: String) : UiText
}
