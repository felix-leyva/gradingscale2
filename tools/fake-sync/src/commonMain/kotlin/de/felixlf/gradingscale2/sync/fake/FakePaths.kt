package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Slash paths in an immutable JSON tree. As on the server, `null` removes and an empty object does not exist. */
internal object FakePaths {
    private val forbidden = charArrayOf('.', '$', '#', '[', ']')

    /** The server answers 400 for a forbidden key and for two paths of one `PATCH` where one is inside the other. */
    fun areValid(paths: Set<String>): Boolean {
        val split = paths.map { it.split('/') }
        val keysAreValid = split.all { keys -> keys.all { it.isNotEmpty() && it.indexOfAny(forbidden) < 0 } }
        return keysAreValid && split.none { keys -> (1 until keys.size).any { keys.take(it).joinToString("/") in paths } }
    }

    fun get(tree: JsonElement, keys: List<String>): JsonElement =
        keys.fold(tree) { node, key -> (node as? JsonObject)?.get(key) ?: JsonNull }

    fun set(tree: JsonObject, keys: List<String>, value: JsonElement): JsonObject {
        val key = keys.first()
        val child = if (keys.size == 1) pruned(value) else set(tree[key] as? JsonObject ?: JsonObject(emptyMap()), keys.drop(1), value)
        val isGone = child is JsonNull || (child is JsonObject && child.isEmpty())
        return JsonObject(if (isGone) tree - key else tree + (key to child))
    }

    private fun pruned(value: JsonElement): JsonElement = if (value !is JsonObject) {
        value
    } else {
        JsonObject(value.mapValues { pruned(it.value) }.filterValues { it !is JsonNull && !(it is JsonObject && it.isEmpty()) })
    }
}
