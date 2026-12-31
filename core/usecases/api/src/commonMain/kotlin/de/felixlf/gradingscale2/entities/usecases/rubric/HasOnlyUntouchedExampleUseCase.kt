package de.felixlf.gradingscale2.entities.usecases.rubric

/** A new install has the example rubric, so "no rubric" no longer tells that a device is new. False if it cannot be told. */
fun interface HasOnlyUntouchedExampleUseCase {
    suspend operator fun invoke(): Boolean
}
