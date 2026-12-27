package de.felixlf.gradingscale2.storage

import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.storeOf
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Configuration for persistent storage.
 */
data class StorageConfig(
    val enableLogging: Boolean = true,
    val clearOnError: Boolean = true,
    val json: Json = defaultJson,
) {
    companion object {
        /**
         * Default JSON configuration for storage.
         */
        val defaultJson = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = false // Minimize storage size
        }
    }
}

/**
 * Factory for creating persistent KStore instances.
 */
object PersistentStoreFactory {

    /**
     * Creates a persistent KStore using platform-specific storage.
     *
     * @param default The default value when no data is stored
     * @param serializer The serializer for the data type
     * @param storageKey The unique key for storage
     * @param config Storage configuration options
     * @return A KStore instance with persistence
     */
    inline fun <reified T : Any> create(
        default: T,
        serializer: KSerializer<T>,
        storageKey: String,
        config: StorageConfig = StorageConfig(),
    ): KStore<T> {
        return storeOf(
            default = default,
            codec = WasmJsStorageCodec(
                serializer = serializer,
                storageKey = storageKey,
                config = config,
            ),
        )
    }
}

/**
 * Codec implementation for WasmJS persistent storage.
 */
class WasmJsStorageCodec<T : Any>(
    private val serializer: KSerializer<T>,
    private val storageKey: String,
    private val config: StorageConfig = StorageConfig(),
    private val storage: KeyValueStorage = DefaultKeyValueStorage,
) : Codec<T> {

    override suspend fun encode(value: T?) {
        try {
            if (value != null) {
                val jsonString = config.json.encodeToString(serializer, value)
                storage.setItem(storageKey, jsonString)
                if (config.enableLogging) {
                    println("✅ Persisted $storageKey (${jsonString.length} chars)")
                }
            } else {
                storage.removeItem(storageKey)
                if (config.enableLogging) {
                    println("🗑️ Removed $storageKey from storage")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (config.enableLogging) {
                println("❌ Failed to encode $storageKey: ${e.message}")
            }
            throw e
        }
    }

    override suspend fun decode(): T? {
        val jsonString = readRawText()
        if (jsonString.isNullOrEmpty()) return null
        return try {
            val decoded = config.json.decodeFromString(serializer, jsonString)
            log { "✅ Loaded $storageKey (${jsonString.length} chars)" }
            decoded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log { "❌ Failed to decode $storageKey: ${e.message}" }
            if (config.clearOnError) moveToBackup(jsonString)
            null
        }
    }

    private fun readRawText(): String? =
        try {
            storage.getItem(storageKey).also { if (it.isNullOrEmpty()) log { "ℹ️ No data found for $storageKey" } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log { "❌ Failed to read $storageKey: ${e.message}" }
            null
        }

    /**
     * The app starts empty and its next save replaces [storageKey], so this copy is all that is left of the user's data.
     * The original is removed first: both together may not fit into the browser's storage limit.
     */
    private fun moveToBackup(rawText: String) {
        tryStorage("clear corrupted data for") { removeItem(storageKey) }
        val saved = tryStorage("back up corrupted data for") { setItem(freeBackupKey(), rawText) }
        if (!saved) tryStorage("restore corrupted data for") { setItem(storageKey, rawText) }
    }

    /** At most two copies, each can be as large as the store: the first one is never replaced, the second is the newest. */
    private fun freeBackupKey(): String {
        val firstBackupKey = StorageUtils.firstBackupKey(storageKey)
        return if (storage.getItem(firstBackupKey) == null) firstBackupKey else StorageUtils.secondBackupKey(storageKey)
    }

    private fun tryStorage(action: String, block: KeyValueStorage.() -> Unit): Boolean =
        try {
            storage.block()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log { "⚠️ Failed to $action $storageKey: ${e.message}" }
            false
        }

    private inline fun log(message: () -> String) {
        if (config.enableLogging) println(message())
    }
}
