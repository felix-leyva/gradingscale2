package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState

/** What is remembered once the engine has gone from [previous] to [reached]. */
internal fun FirstSyncMemory.after(previous: SyncSetupState, reached: SyncSetupState): FirstSyncMemory = when (reached) {
    // Signed out, or nothing to do: the next sign-in starts afresh.
    SyncSetupState.Off, SyncSetupState.WaitsForEmail -> FirstSyncMemory()
    SyncSetupState.Looking -> copy(isNewSignIn = true)
    is SyncSetupState.Asks -> newQuestion((previous as? SyncSetupState.Asks)?.question, reached.question)
    // The engine can get through on its own: "nothing was changed" is not true any more.
    is SyncSetupState.SettingUp, SyncSetupState.Done -> copy(nothingChanged = null, isRetrying = false)
    is SyncSetupState.NotNow -> notNow(reached.reason)
}

/** A pause replaces a message which is held: nobody listens to its "Try again" any more. */
private fun FirstSyncMemory.notNow(obstacle: SetupObstacle): FirstSyncMemory {
    val isHeldButPaused = nothingChanged != null && obstacle is SetupObstacle.Paused
    return if (isRetrying || isHeldButPaused) copy(nothingChanged = obstacle, isRetrying = false) else this
}

/** A choice made for one account is never preselected for another. */
private fun FirstSyncMemory.newQuestion(before: SyncSetupQuestion?, question: SyncSetupQuestion): FirstSyncMemory {
    val isUnchosen = answer == AnswerStage.None && (before == null || !before.isAboutTheSameAs(question))
    return copy(
        isNewSignIn = true,
        usesAccountOnly = usesAccountOnly && !isUnchosen,
        replaces = replaces && !isUnchosen,
        nothingChanged = nothingChanged.takeUnless { isRetrying },
        isRetrying = false,
    )
}

private fun SyncSetupQuestion.isAboutTheSameAs(other: SyncSetupQuestion): Boolean = when (this) {
    is SyncSetupQuestion.BothHaveData -> other is SyncSetupQuestion.BothHaveData && other.accountUid == accountUid
    is SyncSetupQuestion.DataOfOtherAccount ->
        other is SyncSetupQuestion.DataOfOtherAccount && other.accountUid == accountUid && other.ownerUid == ownerUid
}
