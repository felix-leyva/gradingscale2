package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * For an open editor, when somebody else stored a change of its rubric: combines the two by the rule of
 * [SaveEditedRubricUseCase], so that taking a change in and saving never disagree. Writes nothing.
 *
 * [base] and [edited] as for the save. An editor that goes on with [CombinedRubric.merged] must take
 * [CombinedRubric.stored] as its next base in the same step: with one of them alone, its next save would undo the change.
 *
 * [beforeTyping] is [base] with an older version of the parts that the teacher is typing: they win over storage although [base]
 * has them already, because each pause in typing is saved (#372). The same as [base] if nobody types. The report still compares
 * with [base], so a typed part that storage has otherwise is overruled there, and the editor has to save it again.
 *
 * None: the rubric is not stored any more or could not be read, so the editor keeps what it has.
 */
fun interface CombineWithStoredRubricUseCase {
    suspend operator fun invoke(base: Rubric, edited: Rubric, beforeTyping: Rubric): Option<CombinedRubric>
}
