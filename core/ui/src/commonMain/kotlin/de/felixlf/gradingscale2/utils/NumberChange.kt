package de.felixlf.gradingscale2.utils

/** What a new number behind a field means for the text in it. See [NumberFieldMemory.numberIs]. */
internal enum class NumberChange {
    /** The same number: at most the way it is written changed. */
    None,

    /** The state has the number this field sent last. */
    Answer,

    /** The state has a number this field sent before the last one, which is still on its way. */
    LateAnswer,

    /** Something else changed the number: a stepper, a chosen grade, another field. */
    Real,
}
