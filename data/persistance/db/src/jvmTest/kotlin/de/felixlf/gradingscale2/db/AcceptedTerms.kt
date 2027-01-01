package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.restore.AccountAdmin
import de.felixlf.gradingscale2.entities.sync.StudentDataTerms
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** The record that an account has accepted the terms for students' data: without it the server refuses its first push. */
internal object AcceptedTerms {
    private val record: JsonObject = buildJsonObject {
        put("v", StudentDataTerms.VERSION)
        put("at", 1)
    }

    fun path(uid: String): String = "users/$uid/meta/terms"

    fun FakeSyncServer.acceptTerms(uid: String = "uid-1") = write(path(uid), record)

    /** The teacher of [uid] has never been asked, whatever a helper of a test has accepted. */
    fun FakeSyncServer.forgetTerms(uid: String = "uid-1") = write(path(uid), JsonNull)

    fun AccountAdmin.acceptTerms(uid: String) = update(mapOf(path(uid) to record))

    /**
     * Everything goes but the acceptance, as `RESTORE.md` tells the owner to leave it. Without it the rules would refuse a new
     * epoch too, and a test could not see that no device tries to make one.
     */
    fun FakeSyncServer.emptyAccount(uid: String = "uid-1") {
        write("users/$uid", JsonNull)
        acceptTerms(uid)
    }

    /** What [emptyAccount] leaves. */
    val emptied: JsonObject = buildJsonObject { putJsonObject("meta") { put("terms", record) } }

    /** For a new device of an account: an acceptance stays as it is, and a deleted account is not made again. */
    fun FakeSyncServer.acceptTermsIfNew(uid: String) {
        if (read(path(uid)) is JsonNull && read("accountState/$uid") is JsonNull) acceptTerms(uid)
    }
}
