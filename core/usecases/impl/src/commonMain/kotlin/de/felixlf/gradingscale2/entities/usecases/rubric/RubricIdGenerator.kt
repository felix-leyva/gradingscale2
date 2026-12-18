package de.felixlf.gradingscale2.entities.usecases.rubric

internal fun interface RubricIdGenerator {
    operator fun invoke(): String
}
