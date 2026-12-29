package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The step for [state] and what is remembered; [shown] stays while the engine carries out an answer to it. */
internal fun firstSyncStep(state: SyncSetupState, memory: FirstSyncMemory, shown: FirstSyncStep, now: Long): FirstSyncStep {
    memory.nothingChanged?.let { return FirstSyncStep.NothingChanged(it) }
    return when (state) {
        is SyncSetupState.Asks -> questionStep(state.question, memory, now)
        is SyncSetupState.SettingUp -> progressStep(state, memory)
        // Also between the tap and the answer: the engine looks again before it writes.
        SyncSetupState.Looking -> shown.takeIf { memory.answer == AnswerStage.Sent && it is FirstSyncStep.Question }
            ?: FirstSyncStep.Hidden
        else -> FirstSyncStep.Hidden
    }
}

private fun questionStep(question: SyncSetupQuestion, memory: FirstSyncMemory, now: Long): FirstSyncStep = when {
    memory.isPostponed || memory.isDismissedWhileSent -> FirstSyncStep.Hidden
    question is SyncSetupQuestion.BothHaveData -> FirstSyncStep.BothHaveData(
        question = question,
        usesAccountOnly = memory.usesAccountOnly,
        isAskedAgain = memory.isAskedAgain,
        changedAgo = question.changedAgo(now),
    )
    question is SyncSetupQuestion.DataOfOtherAccount ->
        FirstSyncStep.OtherAccount(question, replaces = memory.replaces, isAskedAgain = memory.isAskedAgain)
    else -> FirstSyncStep.Hidden
}

/** The clock of this device can be behind that of the server. */
private fun SyncSetupQuestion.BothHaveData.changedAgo(now: Long): Duration? =
    (lastChange ?: lastDevice?.lastSeen)?.let { (now - it).coerceAtLeast(0).milliseconds }

/** A download by itself has its card on the screen; the window is for what the teacher started or what goes up. */
private fun progressStep(state: SyncSetupState.SettingUp, memory: FirstSyncMemory): FirstSyncStep {
    val isAutomaticUpload = memory.isNewSignIn && state.progress.direction == SetupDirection.Upload && memory.isProgressDue
    return if (!memory.isProgressHidden && (memory.hasAnswered || isAutomaticUpload)) {
        FirstSyncStep.Progress(state.progress.direction, state.progress.parts)
    } else {
        FirstSyncStep.Hidden
    }
}
