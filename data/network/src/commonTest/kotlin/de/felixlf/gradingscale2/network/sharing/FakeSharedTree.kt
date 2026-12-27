package de.felixlf.gradingscale2.network.sharing

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** A database as one JSON tree: writing null deletes, and a node without children is not there. */
internal class FakeSharedTree {
    private var root = JsonObject(emptyMap())

    operator fun get(path: String): JsonElement =
        segments(path).fold(root as JsonElement) { node, key -> (node as? JsonObject)?.get(key) ?: JsonNull }

    operator fun set(path: String, value: JsonElement) {
        root = write(root, segments(path), value) as? JsonObject ?: JsonObject(emptyMap())
    }

    fun exists(path: String): Boolean = get(path) != JsonNull

    private fun segments(path: String) = path.split('/').filter { it.isNotEmpty() }

    private fun write(node: JsonElement, path: List<String>, value: JsonElement): JsonElement {
        if (path.isEmpty()) return value
        val children = (node as? JsonObject).orEmpty()
        val child = write(children[path.first()] ?: JsonNull, path.drop(1), value)
        val changed = if (child == JsonNull) children - path.first() else children + (path.first() to child)
        return if (changed.isEmpty()) JsonNull else JsonObject(changed)
    }
}
