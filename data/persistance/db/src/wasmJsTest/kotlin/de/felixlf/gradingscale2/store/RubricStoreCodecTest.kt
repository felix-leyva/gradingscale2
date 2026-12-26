package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.storage.KeyValueStorage
import de.felixlf.gradingscale2.storage.StorageConfig
import de.felixlf.gradingscale2.storage.StorageUtils
import de.felixlf.gradingscale2.storage.WasmJsStorageCodec
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Compiled only for now: this module's wasm test task is disabled in its build file. Decodes pre-classes JSON
 * through the real codec, whose clearOnError would otherwise move every rubric to a backup key and start empty.
 */
class RubricStoreCodecTest {

    private class InMemoryStorage(initial: Map<String, String>) : KeyValueStorage {
        val backing = initial.toMutableMap()

        override fun getItem(key: String): String? = backing[key]

        override fun setItem(key: String, value: String) {
            backing[key] = value
        }

        override fun removeItem(key: String) {
            backing.remove(key)
        }

        override fun clear() = backing.clear()
    }

    private val legacyJson = """
        {"rubrics":[],
         "evaluations":[{"id":"e1","rubricId":"r1","name":"Oral","groupName":"9b","students":[{"id":"s1","name":"Anna"}]}],
         "criterionGrades":[{"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"g1","exactPercent":null}]}
    """.trimIndent()

    @Test
    fun codec_decodes_v1_without_clearing_the_key() = runTest {
        val storage = InMemoryStorage(mapOf(StorageUtils.Keys.RUBRICS to legacyJson))
        val codec = WasmJsStorageCodec(
            serializer = RubricStoreData.serializer(),
            storageKey = StorageUtils.Keys.RUBRICS,
            config = StorageConfig(enableLogging = false, clearOnError = true),
            storage = storage,
        )

        val decoded = assertNotNull(codec.decode())

        assertEquals(legacyJson, storage.backing[StorageUtils.Keys.RUBRICS])
        val migrated = RubricStoreMigration.migrate(decoded)
        assertEquals(listOf("class-e1"), migrated.classes.map { it.id })
        assertEquals("e1/s1", migrated.criterionGrades.single().studentId)
    }

    @Test
    fun rubric_store_codec_keeps_damaged_grades_and_saves_them_again() = runTest {
        val json = """{"criterionGrades":[
            {"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"g1","exactPercent":1e999},
            {"evaluationId":"e1","studentId":"s1","criterionId":"c2","levelKey":"g1","exactPercent":1.5}]}"""
        val storage = InMemoryStorage(mapOf(StorageUtils.Keys.RUBRICS to json))
        val codec = WasmJsStorageCodec(
            serializer = RubricStoreData.serializer(),
            storageKey = StorageUtils.Keys.RUBRICS,
            config = rubricStorageConfig,
            storage = storage,
        )

        val decoded = assertNotNull(codec.decode())
        codec.encode(decoded)

        assertEquals(listOf(Double.POSITIVE_INFINITY, 1.5), decoded.criterionGrades.map { it.exactPercent })
        assertEquals(setOf(StorageUtils.Keys.RUBRICS), storage.backing.keys)
        assertEquals(decoded, codec.decode())
    }
}
