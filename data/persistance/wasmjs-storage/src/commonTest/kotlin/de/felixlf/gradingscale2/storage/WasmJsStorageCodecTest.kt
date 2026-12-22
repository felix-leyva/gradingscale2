package de.felixlf.gradingscale2.storage

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WasmJsStorageCodecTest {

    @Serializable
    private data class SamplePayload(val name: String)

    @Test
    fun decode_clears_corrupted_json_and_returns_null() = runTest {
        val backing = mutableMapOf("test_key" to "{corrupted")
        val inMemoryStorage = object : KeyValueStorage {
            override fun getItem(key: String): String? = backing[key]
            override fun setItem(key: String, value: String) {
                backing[key] = value
            }

            override fun removeItem(key: String) {
                backing.remove(key)
            }

            override fun clear() {
                backing.clear()
            }
        }

        val codec = WasmJsStorageCodec(
            serializer = SamplePayload.serializer(),
            storageKey = "test_key",
            config = StorageConfig(enableLogging = false, clearOnError = true),
            storage = inMemoryStorage,
        )

        assertNull(codec.decode())
        assertEquals(false, backing.containsKey("test_key"))
    }

    @Test
    fun storageKeysIncludeRubrics() {
        assertEquals("grading_scale_rubrics", StorageUtils.Keys.RUBRICS)
        assertEquals(true, StorageUtils.Keys.all.contains(StorageUtils.Keys.RUBRICS))
    }

    @Test
    fun decode_corrupt_keepsBackup() = runTest {
        val storage = InMemoryStorage("other_key" to "other", "test_key" to "{corrupted")

        assertNull(codecFor(storage).decode())

        assertEquals(mapOf("other_key" to "other", "test_key_corrupt" to "{corrupted"), storage.entries)
    }

    @Test
    fun decode_corruptThreeTimes_keepsFirstAndNewest() = runTest {
        val storage = InMemoryStorage()

        listOf("{corrupted 1", "{corrupted 2", "{corrupted 3").forEach { rawText ->
            storage.entries["test_key"] = rawText
            assertNull(codecFor(storage).decode())
        }

        assertEquals(mapOf("test_key_corrupt" to "{corrupted 1", "test_key_corrupt_2" to "{corrupted 3"), storage.entries)
    }

    @Test
    fun decode_backupWriteFails_putsOriginalBack() = runTest {
        val storage = InMemoryStorage("test_key" to "{corrupted", rejectsWrite = { key, _ -> key.startsWith("test_key_corrupt") })

        assertNull(codecFor(storage).decode())

        assertEquals(mapOf("test_key" to "{corrupted"), storage.entries)
    }

    /** The copy can be as large as the whole store, so it only fits once the original is gone. */
    @Test
    fun decode_corruptInFullStorage_keepsBackup() = runTest {
        val rawText = "{corrupted"
        val storage = InMemoryStorage("test_key" to rawText, rejectsWrite = { _, usedChars -> usedChars > rawText.length })

        assertNull(codecFor(storage).decode())

        assertEquals(mapOf("test_key_corrupt" to rawText), storage.entries)
    }

    @Test
    fun decode_removeItemThrows_stillKeepsBackup() = runTest {
        val storage = InMemoryStorage("test_key" to "{corrupted", rejectsRemove = true)

        assertNull(codecFor(storage).decode())

        assertEquals(mapOf("test_key" to "{corrupted", "test_key_corrupt" to "{corrupted"), storage.entries)
    }

    @Test
    fun decode_everyWriteThrows_returnsNullWithoutThrowing() = runTest {
        val storage = InMemoryStorage("test_key" to "{corrupted", rejectsWrite = { _, _ -> true })

        assertNull(codecFor(storage).decode())
    }

    /** A3-09: a browser that blocks localStorage throws a SecurityError on every access. */
    @Test
    fun decode_getItemThrows_returnsNullAndChangesNothing() = runTest {
        val changedKeys = mutableListOf<String>()
        val blockedStorage = object : KeyValueStorage {
            override fun getItem(key: String): String? = throw RuntimeException("SecurityError")
            override fun setItem(key: String, value: String) = change(key)
            override fun removeItem(key: String) = change(key)
            override fun clear() = change("all")

            private fun change(key: String) {
                changedKeys += key
                throw RuntimeException("SecurityError")
            }
        }

        assertNull(codecFor(blockedStorage).decode())

        assertTrue(changedKeys.isEmpty(), "Data that could not even be read must stay, but changed: $changedKeys")
    }

    @Test
    fun decode_corruptWithoutClearOnError_changesNothing() = runTest {
        val storage = InMemoryStorage("test_key" to "{corrupted")

        assertNull(codecFor(storage, clearOnError = false).decode())

        assertEquals(mapOf("test_key" to "{corrupted"), storage.entries)
    }

    @Test
    fun decode_valid_returnsValueAndLeavesStorageAlone() = runTest {
        val stored = mapOf("test_key" to """{"name":"Mia"}""", "test_key_corrupt" to "{corrupted")
        val storage = InMemoryStorage(*stored.toList().toTypedArray())

        assertEquals(SamplePayload("Mia"), codecFor(storage).decode())

        assertEquals(stored, storage.entries)
    }

    private fun codecFor(storage: KeyValueStorage, clearOnError: Boolean = true) = WasmJsStorageCodec(
        serializer = SamplePayload.serializer(),
        storageKey = "test_key",
        config = StorageConfig(enableLogging = false, clearOnError = clearOnError),
        storage = storage,
    )

    /** [rejectsWrite] gets the key and the number of characters all values would then use, like a browser quota. */
    private class InMemoryStorage(
        vararg initialEntries: Pair<String, String>,
        private val rejectsRemove: Boolean = false,
        private val rejectsWrite: (key: String, usedChars: Int) -> Boolean = { _, _ -> false },
    ) : KeyValueStorage {
        val entries = mutableMapOf(*initialEntries)

        override fun getItem(key: String): String? = entries[key]

        override fun setItem(key: String, value: String) {
            val usedChars = (entries - key).values.sumOf { it.length } + value.length
            if (rejectsWrite(key, usedChars)) throw RuntimeException("QuotaExceededError")
            entries[key] = value
        }

        override fun removeItem(key: String) {
            if (rejectsRemove) throw RuntimeException("SecurityError")
            entries.remove(key)
        }

        override fun clear() = entries.clear()
    }
}
