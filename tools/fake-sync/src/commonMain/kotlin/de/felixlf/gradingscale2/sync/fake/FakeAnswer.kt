package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement

/** Not a data class: the body holds pupil names. */
class FakeAnswer(
    val status: Int,
    val body: JsonElement,
)
