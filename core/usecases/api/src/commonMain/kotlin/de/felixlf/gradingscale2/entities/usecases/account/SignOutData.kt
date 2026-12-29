package de.felixlf.gradingscale2.entities.usecases.account

/** What the teacher chose to happen with the data on this device. */
sealed interface SignOutData {
    data object Keep : SignOutData

    /**
     * Everything the teacher made or imported goes, the weighted calculator too. The sheet says that the calculator is not
     * synced and does not come back, always and before the choice.
     *
     * [accepted] is empty at first. After [SignOutProblem.MayLose] the sheet names each part of that loss: how many changes
     * exist only here, that the server could not be asked and this may be the last copy, and that data of the previous app,
     * which is shown nowhere, was not taken over. Only if the teacher agrees to all of it, pass the same loss here.
     */
    data class Remove(val accepted: SignOutLoss = SignOutLoss()) : SignOutData
}
