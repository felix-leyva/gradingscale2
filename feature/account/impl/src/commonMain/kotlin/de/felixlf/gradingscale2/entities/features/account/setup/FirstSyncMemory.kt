package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle

/**
 * What [de.felixlf.gradingscale2.entities.sync.setup.SyncSetup] does not keep: what this sign-in has shown and what the
 * teacher said to it. A new one for each sign-in.
 */
internal data class FirstSyncMemory(
    /** The first sync started in this run of the app, not before a restart. */
    val isNewSignIn: Boolean = false,
    val hasAnswered: Boolean = false,
    val isProgressDue: Boolean = false,
    val isProgressHidden: Boolean = false,
    /** After "Close" or "Not now": no question until the teacher does something about the account. */
    val isPostponed: Boolean = false,
    /** Held until a tap, although the engine tries again on its own. */
    val nothingChanged: SetupObstacle? = null,
    /** "Try again" was tapped, and the engine has not reached anything yet. */
    val isRetrying: Boolean = false,
    val usesAccountOnly: Boolean = false,
    /** What is selected about the data of another account; [isReplaceConfirmed] once the engine has taken that answer. */
    val replaces: Boolean = false,
    val isReplaceConfirmed: Boolean = false,
    val isAskedAgain: Boolean = false,
    val answer: AnswerStage = AnswerStage.None,
    /** The question as it was when the teacher answered it: a newer one under the closing window was not seen. */
    val answering: FirstSyncStep.Question? = null,
    val isSigningOut: Boolean = false,
    val hasSignOutFailed: Boolean = false,
)
