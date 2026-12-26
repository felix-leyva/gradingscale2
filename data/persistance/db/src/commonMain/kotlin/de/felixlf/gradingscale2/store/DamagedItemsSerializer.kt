package de.felixlf.gradingscale2.store

import arrow.core.raise.catch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.doubleOrNull

/**
 * Sets the items of [itemsKey] that do not decode aside under [damagedKey] in memory and writes them back into
 * [itemsKey]. Without this, one bad item would fail the whole store, and the codec would start the app empty.
 */
internal abstract class DamagedItemsSerializer<T : Any>(
    generatedSerializer: KSerializer<T>,
    private val itemSerializer: KSerializer<*>,
    private val itemsKey: String,
    private val damagedKey: String,
) : JsonTransformingSerializer<T>(generatedSerializer) {

    override fun transformDeserialize(element: JsonElement): JsonElement {
        val root = element as? JsonObject ?: return element
        val items = root[itemsKey] as? JsonArray ?: return element
        val (readable, damaged) = items.partition(::isReadable)
        return JsonObject(root + (itemsKey to JsonArray(readable)) + (damagedKey to JsonArray(damaged.map { it.encodable() })))
    }

    override fun transformSerialize(element: JsonElement): JsonElement {
        val root = element as? JsonObject ?: return element
        val damaged = root[damagedKey] as? JsonArray ?: return element
        val items = root[itemsKey] as? JsonArray ?: JsonArray(emptyList())
        return JsonObject(root - damagedKey + (itemsKey to JsonArray(items + damaged)))
    }

    private fun isReadable(item: JsonElement): Boolean =
        catch({
            itemJson.decodeFromJsonElement(itemSerializer, item)
            true
        }) { _: IllegalArgumentException -> false }

    /** `NaN` or `1e999` can be read leniently but not written: kept as text, so that they cannot block every later save. */
    private fun JsonElement.encodable(): JsonElement = when (this) {
        is JsonObject -> JsonObject(mapValues { (_, value) -> value.encodable() })
        is JsonArray -> JsonArray(map { it.encodable() })
        is JsonPrimitive -> if (!isString && doubleOrNull?.isFinite() == false) JsonPrimitive(content) else this
    }

    private companion object {
        /** Reads like the store's own `Json`. */
        val itemJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }
}
