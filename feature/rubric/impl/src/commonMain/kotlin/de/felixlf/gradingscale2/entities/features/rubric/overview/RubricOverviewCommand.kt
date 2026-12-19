package de.felixlf.gradingscale2.entities.features.rubric.overview

/** The route argument arrives as a command (Load) instead of a Koin parameter, so the constructor stays default-free. */
internal sealed interface RubricOverviewCommand {
    data class Load(val rubricId: String) : RubricOverviewCommand
}
