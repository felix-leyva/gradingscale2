package de.felixlf.gradingscale2.entities.examples

import arrow.core.Option

/** The one example inside the app, so that a first start without a network has it too. */
fun interface BundledExampleRubric {
    /** In the language of the app. None if there is none in it or it cannot be read. */
    suspend fun load(): Option<BundledExample>
}
