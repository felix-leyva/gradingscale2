package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** Two teachers with an account and online data. */
internal class OnlineWorld {
    val server = FakeSyncServer()
    val logins = mutableSetOf(TEACHER, OTHER)

    init {
        logins.forEach { server.write("users/$it/rows/classes~k1/name", JsonPrimitive("9b")) }
    }

    fun hasData(uid: String): Boolean = server.read("users/$uid") != JsonNull

    fun isMarked(uid: String): Boolean = server.read("accountState/$uid/deleting") != JsonNull

    fun mark(uid: String) = server.write("accountState/$uid/deleting", JsonPrimitive(1))
}
