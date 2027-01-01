package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState

/** What is remembered once [answer] has come back, with the engine at [reached]. */
internal fun FirstSyncMemory.afterAnswer(answer: SyncSetupAnswer, reached: SyncSetupState): FirstSyncMemory {
    val isAskedAgain = answer == SyncSetupAnswer.AskedAgain
    return copy(
        answer = AnswerStage.None,
        hasAnswered = answer == SyncSetupAnswer.Done,
        isAskedAgain = isAskedAgain,
        // Consent to what was shown before is none to what is shown now.
        usesAccountOnly = usesAccountOnly && !isAskedAgain,
        replaces = replaces && !isAskedAgain,
        isReplaceConfirmed = isReplaceConfirmedAfter(answer),
        nothingChanged = obstacleAfter(answer, reached),
    )
}

/** Only the answer tells: the engine can ask for the terms before and after the teacher has agreed to replace. */
private fun FirstSyncMemory.isReplaceConfirmedAfter(answer: SyncSetupAnswer): Boolean =
    if (answer == SyncSetupAnswer.AnotherQuestion) answering is FirstSyncStep.OtherAccount else isReplaceConfirmed

/** The engine may already be looking again, on its own or on a late "retry": the failed answer is still told. */
private fun obstacleAfter(answer: SyncSetupAnswer, reached: SyncSetupState): SetupObstacle? {
    if (answer == SyncSetupAnswer.Done) return null
    val isLookingAgain = reached is SyncSetupState.Asks || reached == SyncSetupState.Looking
    return (reached as? SyncSetupState.NotNow)?.reason
        ?: SetupObstacle.TryLater.takeIf { answer == SyncSetupAnswer.NotNow && isLookingAgain }
}
