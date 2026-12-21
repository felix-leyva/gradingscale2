package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.rubric.SchoolClassNames
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Transitional until #22. Either branch is one atomic write, so a failed create leaves no orphan class behind. */
internal class CreateEvaluationForGroupUseCaseImpl(
    private val evaluationRepository: EvaluationRepository,
    private val schoolClassRepository: SchoolClassRepository,
    private val idGenerator: RubricIdGenerator,
) : CreateEvaluationForGroupUseCase {
    override suspend fun invoke(rubricId: String, name: String, groupName: String): Option<String> = option {
        val classes = ensureNotNull(
            withTimeoutOrNull(EditEvaluationUseCase.READ_TIMEOUT_MILLIS) { schoolClassRepository.getAllClasses().first() },
        )
        val matchingClass = classes.firstOrNull { !it.archived && SchoolClassNames.matches(it.name, groupName) }
        val evaluationId = idGenerator()
        if (matchingClass != null) {
            evaluationRepository.upsertEvaluation(draft(evaluationId, rubricId, name, matchingClass.id)).bind()
        } else {
            val newClass = SchoolClass(id = idGenerator(), name = groupName.trim())
            evaluationRepository.insertWithNewClass(draft(evaluationId, rubricId, name, newClass.id), newClass).bind()
        }
    }

    private fun draft(evaluationId: String, rubricId: String, name: String, classId: String) =
        Evaluation(id = evaluationId, rubricId = rubricId, name = name.trim(), classId = classId)
}
