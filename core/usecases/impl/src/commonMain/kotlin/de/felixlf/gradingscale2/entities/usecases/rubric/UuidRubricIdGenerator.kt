package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlin.uuid.Uuid

internal class UuidRubricIdGenerator : RubricIdGenerator {
    override fun invoke(): String = Uuid.random().toString()
}
