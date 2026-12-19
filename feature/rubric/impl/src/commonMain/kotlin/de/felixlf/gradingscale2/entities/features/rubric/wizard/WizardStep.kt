package de.felixlf.gradingscale2.entities.features.rubric.wizard

/** The five wizard steps in order; the ordinal drives "Step n of 5", the progress bar and the rail. */
internal enum class WizardStep {
    Basics,
    Criteria,
    Levels,
    Descriptors,
    Review,
}
