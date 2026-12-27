package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** One `PATCH` under `/users/{uid}`: the database before it and as it would be after it, which is what rules compare. */
internal class FakeBatch(
    private val before: JsonObject,
    val uid: String,
    val identity: FakeIdentity,
    writes: Map<String, JsonElement>,
    val now: Long,
) {
    val paths: List<List<String>> = writes.keys.map { it.split('/') }

    val result: JsonObject = writes.entries.fold(before) { tree, (path, value) ->
        FakePaths.set(tree, listOf("users", uid) + path.split('/'), value)
    }

    fun old(path: String): JsonElement = FakePaths.get(before, userPath(path))

    fun new(path: String): JsonElement = FakePaths.get(result, userPath(path))

    fun database(path: String): JsonElement = FakePaths.get(before, path.split('/'))

    private fun userPath(path: String) = listOf("users", uid) + path.split('/')
}
