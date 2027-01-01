package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/**
 * What the teacher is told when [choice] has led to [next]. Only the two ways forward are another question: any other one means
 * that the answer did not fit. It depends on the answer alone, because the same "replace" can be given again after the terms
 * were put off.
 */
internal fun answerAfter(choice: TakeOverChoice, next: SyncSetupQuestion): SyncSetupAnswer {
    val isForward = when (choice) {
        is TakeOverChoice.ReplaceOtherData -> next is SyncSetupQuestion.AcceptTerms
        is TakeOverChoice.AcceptTerms -> next is SyncSetupQuestion.BothHaveData
        TakeOverChoice.Automatic, is TakeOverChoice.Combine, is TakeOverChoice.UseAccountData -> false
    }
    return if (isForward) SyncSetupAnswer.AnotherQuestion else SyncSetupAnswer.AskedAgain
}
