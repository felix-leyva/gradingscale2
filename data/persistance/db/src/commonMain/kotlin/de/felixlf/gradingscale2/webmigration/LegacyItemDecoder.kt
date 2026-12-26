package de.felixlf.gradingscale2.webmigration

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.catch
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.store.storedId
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement

/** Decodes item by item, so that one bad item never blocks the others. */
internal object LegacyItemDecoder {
    fun <T> decode(items: List<JsonElement>, kind: DamagedDataKind, serializer: KSerializer<T>): LegacyFiltered<T> {
        val decoded = items.map { item -> item to decodeOrNone(item, serializer) }
        return LegacyFiltered(
            kept = decoded.mapNotNull { (_, value) -> value.getOrNull() }.toImmutableList(),
            skipped = decoded
                .filter { (_, value) -> value.isNone() }
                .map { (item, _) -> LegacySkip(kind, idOf(item), UNREADABLE) }
                .toImmutableList(),
        )
    }

    fun <T> decodeOrNone(item: JsonElement, serializer: KSerializer<T>): Option<T> =
        catch({ Some(LegacyJson.format.decodeFromJsonElement(serializer, item)) }) { _: IllegalArgumentException -> None }

    fun idOf(item: JsonElement): String = item.storedId() ?: "without id"

    private const val UNREADABLE = "stored value cannot be read"
}
