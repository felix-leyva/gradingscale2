package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.serialization.json.JsonElement
import kotlin.test.fail

/** The ways a device gets its owner, each with what it is made of and what must be there afterwards. */
internal enum class SetupFlow(val owner: String, val students: List<String>) {
    Download("uid-1", listOf("Ada", "Ben")),
    Upload("uid-1", listOf("Ada", "Ben")),
    Combine("uid-1", listOf("Ada", "Ben", "Pia")),
    UseAccount("uid-1", listOf("Ada", "Ben")),

    /** The data is of uid-1, with one change which was never sent, and uid-2 signs in. */
    Replace("uid-2", listOf("Pia")),
    ;

    /** Everything before the first sign-in that is looked at. The app is closed afterwards. */
    suspend fun prepare(device: SetupDevice): JsonElement? {
        when (this) {
            Download -> device.fill()
            Upload -> device.world.storeTeacherData()
            Combine, UseAccount -> {
                device.fill()
                device.world.storeOtherData()
            }
            Replace -> return prepareReplacement(device)
        }
        return null
    }

    /** What the teacher does with the question; nothing for the flows without one. */
    fun answer(question: SyncSetupQuestion): (suspend SyncSetup.() -> Unit)? = when (this) {
        Download, Upload -> null
        Combine -> answering<SyncSetupQuestion.BothHaveData>(question) { combine(it) }
        UseAccount -> answering<SyncSetupQuestion.BothHaveData>(question) { useAccountData(it) }
        Replace -> answering<SyncSetupQuestion.DataOfOtherAccount>(question) { replaceOtherData(it) }
    }

    /**
     * Goes on until [device] has its data and rests, over any number of killed processes. A question is answered once in each,
     * as [answer] says.
     */
    suspend fun finish(device: SetupDevice, what: String) {
        var isAnswered = false
        repeat(100) {
            if (!device.isRunning) {
                device.openApp()
                isAnswered = false
            }
            isAnswered = answerOnce(device, isAnswered)
            if (device.state == SyncSetupState.Done && device.ownerUid() == owner) return device.settle()
            device.pass()
        }
        fail("$what did not finish: ${device.state}, owner ${device.ownerUid()}")
    }

    /** Whether the open question is answered now, for the next call. */
    fun answerOnce(device: SetupDevice, isAnswered: Boolean): Boolean {
        val current = device.state
        if (isAnswered || current !is SyncSetupState.Asks) return isAnswered
        val give = answer(current.question) ?: return false
        device.answer(give)
        return true
    }

    private inline fun <reified Question : SyncSetupQuestion> answering(
        question: SyncSetupQuestion,
        crossinline give: suspend SyncSetup.(Question) -> Unit,
    ): suspend SyncSetup.() -> Unit = { give(question as Question) }

    /** Returns what the old account holds: it must stay so. */
    private suspend fun prepareReplacement(device: SetupDevice): JsonElement {
        device.world.storeTeacherData()
        device.openApp()
        device.settle()
        device.accounts.signOut()
        device.pass()
        device.killApp()
        device.world.saveStudent("unsent", "Unsent")
        device.fill("uid-2") { storeOtherData() }
        device.accounts.signInAs("uid-2")
        return device.serverData("uid-1")
    }
}
