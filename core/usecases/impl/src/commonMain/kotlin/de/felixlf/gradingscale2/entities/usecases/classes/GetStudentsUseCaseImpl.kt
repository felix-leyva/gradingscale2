package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal class GetStudentsUseCaseImpl(
    private val studentRepository: StudentRepository,
    private val schoolClassRepository: SchoolClassRepository,
) : GetStudentsUseCase {
    override fun invoke(): Flow<ImmutableList<StudentWithClasses>> =
        combine(studentRepository.getAllStudents(), schoolClassRepository.getAllClasses()) { students, classes ->
            StudentClassIndex.studentsWithClasses(students, classes)
        }.distinctUntilChanged()
}
