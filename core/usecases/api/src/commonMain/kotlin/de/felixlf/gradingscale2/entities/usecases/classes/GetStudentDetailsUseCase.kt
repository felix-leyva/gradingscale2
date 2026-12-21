package de.felixlf.gradingscale2.entities.usecases.classes

import kotlinx.coroutines.flow.Flow

/** The student sheet / panel (screen 59); null once the student is deleted. */
fun interface GetStudentDetailsUseCase {
    operator fun invoke(studentId: String): Flow<StudentDetails?>
}
