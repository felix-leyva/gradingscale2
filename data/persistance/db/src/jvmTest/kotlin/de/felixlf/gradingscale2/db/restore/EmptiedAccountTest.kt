package de.felixlf.gradingscale2.db.restore

import arrow.core.left
import de.felixlf.gradingscale2.db.AcceptedTerms
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * The epoch of the account is gone or lower, and no marker says that the account was deleted. The device then keeps everything
 * and sends nothing, whatever the teacher tries, until an admin repairs the account with an epoch above the known one.
 */
class EmptiedAccountTest {
    private companion object {
        const val ACCOUNT = "users/uid-1"
        const val KNOWN_EPOCH = 2
    }

    private suspend fun SetupDevice.setUp(): JsonObject {
        world.storeTeacherData()
        openApp()
        settle()
        world.server.write("$ACCOUNT/meta/epoch", JsonPrimitive(KNOWN_EPOCH))
        pass(11.minutes)
        assertEquals(KNOWN_EPOCH.toLong(), world.inStore { state.read() }.epoch)
        return world.server.read(ACCOUNT) as JsonObject
    }

    @Test
    fun signing_out_and_in_again_changes_nothing_and_the_repair_brings_all_changes() = listOf<(SetupDevice) -> Unit>(
        { it.world.server.write(ACCOUNT, JsonNull) },
        { it.world.server.write("$ACCOUNT/meta/epoch", JsonPrimitive(1)) },
    ).forEachIndexed { index, empty ->
        setupTest {
            val backup = setUp()
            world.network.setOnline(false)
            world.saveStudent("unsent", "Unsent")
            world.daos.evaluationDao.deleteEvaluation("e1").assertWritten()
            empty(this)
            val server = withoutDevices(world.server.read(ACCOUNT))
            val before = dump()
            world.network.setOnline(true)
            pass(11.minutes)

            signOutOfDevice()
            pass(1.minutes)
            shown.clear()
            accounts.signInAs("uid-1")
            pass(11.minutes)

            assertEquals(listOf<SyncSetupState>(SyncSetupState.Done), shown, "no question, case $index")
            assertEquals(before, dump(), "case $index")
            assertEquals(server, withoutDevices(world.server.read(ACCOUNT)), "case $index")
            val yesToAll = SignOutLoss(unsentChanges = 100, isServerUnchecked = true)
            assertEquals(SignOutProblem.NotOnServer.left(), useSignOut(SignOutData.Remove(yesToAll)), "case $index")
            assertEquals(before, dump(), "case $index")

            AccountRestore(FakeAccountAdmin(world.server), "uid-1").run(backup, minEpoch = KNOWN_EPOCH + 1L)
            accounts.signInAs("uid-1")
            pass(11.minutes)

            assertTrue("Unsent" in names("student"), "case $index")
            assertInSync("uid-1", "case $index")
            val terms = AcceptedTerms.path("uid-1")
            assertEquals((backup.getValue("meta") as JsonObject)["terms"], world.server.read(terms), "case $index")
            val laptop = otherDevice()
            laptop.catchUp()
            assertTrue(laptop.driver.rows("SELECT name FROM student").any { it["name"] == "Unsent" }, "case $index")
            assertFalse(laptop.driver.rows("SELECT id FROM evaluation").any { it["id"] == "e1" }, "case $index")
        }
    }

    /** A sign-out writes that list, and nothing else. */
    private fun withoutDevices(account: JsonElement): JsonElement {
        val meta = (account as? JsonObject)?.get("meta") as? JsonObject ?: return JsonNull
        return JsonObject(account + ("meta" to JsonObject(meta - "devices")))
    }
}
