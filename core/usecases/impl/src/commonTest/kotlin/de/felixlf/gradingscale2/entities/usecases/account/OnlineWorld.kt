package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.OTHER
import de.felixlf.gradingscale2.entities.usecases.account.DeletionDevice.Companion.TEACHER
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** Two teachers with an account and online data. */
internal class OnlineWorld {
    val server = FakeSyncServer()
    val logins = mutableSetOf(TEACHER, OTHER)

    /** The own list of each uid, also of an anonymous session. */
    private val lists = mutableMapOf<String, Set<ShareId>>()

    /** Lines whose item an admin removed. */
    val leftovers = mutableSetOf<ShareId>()

    /** Items which the review script holds: they cannot be removed for the moment. */
    val held = mutableSetOf<ShareId>()

    /** Whose code can never be claimed again. */
    val retiredSharers = mutableSetOf<String>()

    init {
        logins.forEach { server.write("users/$it/rows/classes~k1/name", JsonPrimitive("9b")) }
    }

    fun hasData(uid: String): Boolean = server.read("users/$uid") != JsonNull

    fun isMarked(uid: String): Boolean = server.read("accountState/$uid/deleting") != JsonNull

    fun mark(uid: String) = server.write("accountState/$uid/deleting", JsonPrimitive(1))

    fun share(uid: String, vararg numbers: Int) {
        lists[uid] = linesOf(uid) + numbers.map(::shareId)
    }

    fun linesOf(uid: String): Set<ShareId> = lists[uid].orEmpty()

    fun unshare(uid: String, id: ShareId) {
        lists[uid] = linesOf(uid) - id
    }
}
