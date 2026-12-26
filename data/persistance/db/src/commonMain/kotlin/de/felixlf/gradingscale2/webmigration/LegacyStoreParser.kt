package de.felixlf.gradingscale2.webmigration

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import arrow.core.right
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Splits one stored document into its lists. A document that cannot be split must stop the migration, not look empty. */
internal object LegacyStoreParser {
    /** The items of each of [listKeys], in the order of the keys. A missing or empty document has no items. */
    fun lists(
        store: LegacyStore,
        text: String?,
        vararg listKeys: String,
    ): Either<LegacyMigrationError.UnreadableStore, List<List<JsonElement>>> = either {
        if (text.isNullOrEmpty()) return@either listKeys.map { emptyList() }
        val root = document(store, text).bind()
        listKeys.map { key -> list(store, root, key).bind() }
    }

    private fun document(store: LegacyStore, text: String): Either<LegacyMigrationError.UnreadableStore, JsonObject> = either {
        val root = Either.catch { LegacyJson.format.parseToJsonElement(text) }.getOrNull()
        ensureNotNull(root as? JsonObject) { LegacyMigrationError.UnreadableStore(store) }
    }

    private fun list(
        store: LegacyStore,
        root: JsonObject,
        key: String,
    ): Either<LegacyMigrationError.UnreadableStore, List<JsonElement>> {
        val value = root[key]
        return when {
            value is JsonArray -> value.right()
            value == null && !store.listsAreRequired -> emptyList<JsonElement>().right()
            else -> LegacyMigrationError.UnreadableStore(store).left()
        }
    }
}
