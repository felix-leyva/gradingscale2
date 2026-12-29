package de.felixlf.gradingscale2.entities.sync.setup

import kotlinx.coroutines.flow.StateFlow

/**
 * What has to happen before the signed-in account may sync on this device (#116). Beside
 * [de.felixlf.gradingscale2.entities.sync.SyncService], which only works for data that has an owner already. One instance.
 */
interface SyncSetup {
    val state: StateFlow<SyncSetupState>

    /** Once the database may be used. Calling it again changes nothing. */
    fun start()

    /** After [SyncSetupState.NotNow], and to ask whether the address is confirmed. */
    fun retry()

    /**
     * The answers take the question the teacher has seen. If the situation is another one now (more data, another owner,
     * another sign-in), nothing is done and [state] asks again: consent to 3 classes is none to 4. Close screens that can
     * still write before. Not cancelled with its caller. "Cancel" and "Go back" are the sign-out: nothing was written, so
     * there is nothing to undo.
     */
    suspend fun combine(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer

    /** Removes the data of this device, apart from the weighted calculator, for that of the account. */
    suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer

    /** Removes everything of the previous owner from this device, the calculator too. */
    suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount): SyncSetupAnswer
}
