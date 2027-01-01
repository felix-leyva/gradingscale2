package de.felixlf.gradingscale2.entities.features.account.setup

/**
 * The terms for students' data were put off before they were sent. Agreeing to lose the data of another account is taken back
 * with them: it is asked again together with the terms, which can be much later.
 */
internal fun FirstSyncMemory.afterNotNow(): FirstSyncMemory = copy(
    answer = AnswerStage.None,
    answering = null,
    isPostponed = true,
    replaces = false,
    isReplaceConfirmed = false,
    isAskedAgain = false,
)
