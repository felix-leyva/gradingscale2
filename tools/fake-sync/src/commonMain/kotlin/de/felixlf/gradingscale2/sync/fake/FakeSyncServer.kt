package de.felixlf.gradingscale2.sync.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The sync database in memory, answering like the REST interface does: status codes and JSON, a batch applied as a
 * whole or not at all, and refusals without a reason. It enforces what `firebase/database.rules.json` enforces for
 * `/users`, `/accountState` and `/config`; the contract tests of `:data:network` run against this and against the
 * emulator, so that the two cannot drift apart.
 */
class FakeSyncServer {
    private val database = MutableStateFlow(JsonObject(emptyMap()))
    private val clock = MutableStateFlow(FIRST_TIME)
    private val expiredTokens = MutableStateFlow(emptySet<String>())

    /** Refuses more than the rules do, as rules with a mistake would. The row is as it would be after the write. */
    var refusesRow: (rowKey: String, row: JsonElement) -> Boolean = { _, _ -> false }

    /**
     * Each write is only 1 ms after the one before it, so every row stays in the 10 s that a pull asks for again. A row which a
     * device has skipped would heal by itself, and no test would see it.
     */
    fun advanceTime(milliseconds: Long) {
        clock.update { it + milliseconds }
    }

    /** From now on [idToken] is refused everywhere, as a token is after an hour. */
    fun expire(idToken: String) {
        expiredTokens.update { it + idToken }
    }

    /** `PATCH /users/{uid}`. Returns the status. */
    fun patchUser(uid: String, idToken: String?, body: String): Int {
        val identity = identityOf(idToken) ?: return UNAUTHORIZED
        val writes = parse(body)?.takeIf { FakePaths.areValid(it.keys) } ?: return BAD_REQUEST
        val now = clock.updateAndGet { it + 1 }
        return changing { root ->
            val batch = FakeBatch(root, uid, identity, writes.mapValues { resolve(it.value, now) }, now)
            batch.result.takeIf { FakeRules.allows(batch) && !isRefused(batch) }
        }
    }

    /** `GET /users/{uid}/meta`. */
    fun meta(uid: String, idToken: String?): FakeAnswer = readingUser(uid, idToken) { at("users/$uid/meta") }

    /** `GET /users/{uid}/rows`, ordered by `updatedAt`. */
    fun rows(uid: String, idToken: String?, since: Long, until: Long, limit: Int): FakeAnswer = readingUser(uid, idToken) {
        val rows = at("users/$uid/rows") as? JsonObject ?: return@readingUser JsonNull
        JsonObject(
            rows.entries
                .filter { (_, row) -> updatedAt(row)?.let { it in since..until } == true }
                .sortedWith(compareBy<Map.Entry<String, JsonElement>> { updatedAt(it.value) }.thenBy { it.key })
                .take(limit)
                .associate { it.key to it.value },
        )
    }

    /** `GET /config/sync`, for any signed-in user. */
    fun config(idToken: String?): FakeAnswer = reading(identityOf(idToken) != null) { at("config/sync") }

    /** `GET /accountState/{uid}`. */
    fun accountState(uid: String, idToken: String?): FakeAnswer =
        reading(identityOf(idToken)?.uid == uid) { at("accountState/$uid") }

    /** `PUT /accountState/{uid}/deleting` with the server's time. Returns the status. */
    fun markForDeletion(uid: String, idToken: String?): Int {
        val now = clock.updateAndGet { it + 1 }
        return changing { root ->
            val isAllowed = identityOf(idToken)?.uid == uid && !FakeValues.exists(root.at("accountState/$uid"))
            if (isAllowed) FakePaths.set(root, listOf("accountState", uid, "deleting"), JsonPrimitive(now)) else null
        }
    }

    /** `DELETE /users/{uid}`: like the marker also for a session that may not sync. Returns the status. */
    fun deleteUser(uid: String, idToken: String?): Int = changing { root ->
        val isAllowed = identityOf(idToken)?.uid == uid && FakeValues.exists(root.at("accountState/$uid/deleting"))
        if (isAllowed) FakePaths.set(root, listOf("users", uid), JsonNull) else null
    }

    /** The time of the last accepted write of [uid], for the doorbell. */
    fun lastWrites(uid: String): Flow<JsonElement> = database.map { it.at("users/$uid/meta/lastWrite") }.distinctUntilChanged()

    /** What an admin, or a newer app, could have written: no rules. */
    fun write(path: String, value: JsonElement) {
        database.update { FakePaths.set(it, path.split('/'), value) }
    }

    /** The admin's multi-path update from the root: one commit with one server time and without rules, as a restore makes it. */
    fun update(values: Map<String, JsonElement>) {
        val now = clock.updateAndGet { it + 1 }
        database.update { root ->
            values.entries.fold(root) { changed, (path, value) -> FakePaths.set(changed, path.split('/'), resolve(value, now)) }
        }
    }

    fun read(path: String): JsonElement = database.value.at(path)

    /** Applies [change] as a whole; null refuses it. */
    private fun changing(change: (JsonObject) -> JsonObject?): Int {
        var status = UNAUTHORIZED
        database.update { root ->
            val changed = change(root)
            status = if (changed == null) UNAUTHORIZED else OK
            changed ?: root
        }
        return status
    }

    private fun identityOf(idToken: String?): FakeIdentity? = FakeIdentity.of(idToken?.takeUnless { it in expiredTokens.value })

    private fun isRefused(batch: FakeBatch): Boolean = batch.paths.filter { it.first() == "rows" }.map { it[1] }.distinct()
        .any { refusesRow(it, batch.new("rows/$it")) }

    private fun readingUser(uid: String, idToken: String?, value: JsonObject.() -> JsonElement): FakeAnswer {
        val identity = identityOf(idToken)
        return reading(identity?.uid == uid && identity.maySync, value)
    }

    private fun reading(isAllowed: Boolean, value: JsonObject.() -> JsonElement): FakeAnswer =
        if (isAllowed) FakeAnswer(OK, database.value.value()) else FakeAnswer(UNAUTHORIZED, JsonNull)

    private fun JsonObject.at(path: String): JsonElement = FakePaths.get(this, path.split('/'))

    private fun updatedAt(row: JsonElement): Long? = FakeValues.long((row as? JsonObject)?.get("updatedAt"))

    private fun parse(body: String): JsonObject? = try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

    private fun resolve(value: JsonElement, now: Long): JsonElement = when {
        value == SERVER_TIME -> JsonPrimitive(now)
        value is JsonObject -> JsonObject(value.mapValues { resolve(it.value, now) })
        else -> value
    }

    private companion object {
        const val OK = 200
        const val BAD_REQUEST = 400
        const val UNAUTHORIZED = 401
        const val FIRST_TIME = 1_800_000_000_000L
        val SERVER_TIME = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))
    }
}
