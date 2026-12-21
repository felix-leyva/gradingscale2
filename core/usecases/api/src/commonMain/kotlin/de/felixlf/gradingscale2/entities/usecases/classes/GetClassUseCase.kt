package de.felixlf.gradingscale2.entities.usecases.classes

import kotlinx.coroutines.flow.Flow

/** The class screen; null once the class is deleted, so the screen can close. */
fun interface GetClassUseCase {
    operator fun invoke(classId: String): Flow<ClassDetails?>
}
