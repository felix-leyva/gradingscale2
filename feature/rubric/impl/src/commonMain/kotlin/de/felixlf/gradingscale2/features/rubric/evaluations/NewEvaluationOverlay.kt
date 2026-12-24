package de.felixlf.gradingscale2.features.rubric.evaluations

/**
 * The window over the evaluation list or the editor: the form, or New class opened from it. An enum, because
 * rememberSaveable must be able to put it into an Android Bundle.
 */
internal enum class NewEvaluationOverlay {
    Form,
    NewClass,
}
