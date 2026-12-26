package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.daosimpl.GradeScaleDaoStoreImpl
import de.felixlf.gradingscale2.daosimpl.RubricDaoStoreImpl
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DamagedStoreItemsTest {

    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    /** Same settings as the web storage. */
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = true
    }

    private class JsonTextCodec<T : Any>(
        private val json: Json,
        private val serializer: KSerializer<T>,
        var text: String,
    ) : Codec<T> {
        override suspend fun encode(value: T?) {
            text = value?.let { json.encodeToString(serializer, it) }.orEmpty()
        }

        override suspend fun decode(): T = json.decodeFromString(serializer, text)
    }

    private fun items(text: String, key: String): List<JsonElement> = json.parseToJsonElement(text).jsonObject.getValue(key).jsonArray

    private val damagedWeights =
        """{"id":"r-bad","name":"Secret","gradeScaleId":"gs","criteria":[{"id":"c-bad","name":"Secret","weight":0.5}]}"""
    private val unreadableWithoutId = """{"name":"Secret"}"""
    private val goodRubric = """{"id":"r-ok","name":"Ok","gradeScaleId":"gs","criteria":[{"id":"c-ok","name":"C","weight":1.0}]}"""
    private val rubricStoreText = """{"schemaVersion":2,"rubrics":[$damagedWeights,$goodRubric,$unreadableWithoutId]}"""

    @Test
    fun rubrics_around_a_damaged_one_load_and_the_damaged_ones_stay_stored_through_a_write() = runTest {
        val reporter = RecordingDamagedDataReporter()
        val codec = JsonTextCodec(json, RubricStoreData.serializer(), rubricStoreText)
        val store = storeOf(default = RubricStoreData(), codec = codec)
        val dao = RubricDaoStoreImpl(RubricStoreProvider(store, dispatchers, reporter))
        val added = Rubric("r-new", "New", null, "gs", criteria = persistentListOf(Criterion("c-new", "C", 1.0)))

        assertEquals(listOf("r-ok"), dao.getRubrics().first().map { it.id })
        assertTrue(dao.upsertRubric(added).isSome())
        assertTrue(dao.deleteRubric("r-ok").isSome())

        assertEquals(listOf("r-new"), dao.getRubrics().first().map { it.id })
        val stored = items(codec.text, "rubrics")
        assertEquals(3, stored.size)
        assertEquals(listOf(damagedWeights, unreadableWithoutId).map(json::parseToJsonElement), stored.drop(1))
        assertFalse("damagedRubrics" in codec.text)
        assertTrue(reporter.reports.all { it.kind == DamagedDataKind.RUBRIC && "Secret" !in it.reason })
        assertEquals(setOf("r-bad", "without id"), reporter.reports.map { it.id }.toSet())
    }

    @Test
    fun scales_around_a_damaged_one_load_and_the_damaged_one_stays_stored_through_a_write() = runTest {
        val reporter = RecordingDamagedDataReporter()
        val damaged = """{"id":"0","gradeScaleName":"Secret","totalPoints":0.0,"grades":[]}"""
        val good = """{"id":"s-ok","gradeScaleName":"Ok","totalPoints":10.0,"grades":[]}"""
        val codec = JsonTextCodec(json, GradeScalesStoreData.serializer(), """{"gradeScales":[$damaged,$good]}""")
        val store = storeOf(default = GradeScalesStoreData(persistentListOf()), codec = codec)
        val dao = GradeScaleDaoStoreImpl(GradeScaleStoreProvider(store, dispatchers, reporter))

        assertEquals(listOf("s-ok"), dao.getGradeScales().first().map { it.id })
        assertEquals<Set<String>?>(setOf("s-ok", "0"), dao.getStoredGradeScaleIds().getOrNull())
        assertTrue(dao.upsertGradeScale(GradeScale("s-new", "New", 5.0, persistentListOf())).isSome())
        assertTrue(dao.deleteGradeScale("s-ok").isSome())

        val stored = items(codec.text, "gradeScales")
        assertEquals(2, stored.size)
        assertEquals(json.parseToJsonElement(damaged), stored.last())
        assertEquals("0", reporter.reports.first().id)
        assertEquals(DamagedDataKind.GRADE_SCALE, reporter.reports.first().kind)
    }

    /** Readable leniently but not writable as numbers: they must not make every later save fail. */
    @Test
    fun a_non_finite_literal_in_a_damaged_item_does_not_block_saving() {
        val text = """{"gradeScales":[{"id":"nan","gradeScaleName":"x","totalPoints":NaN,"grades":[]},""" +
            """{"id":"huge","gradeScaleName":"x","totalPoints":1e999,"grades":[]}]}"""

        val decoded = json.decodeFromString(GradeScalesStoreData.serializer(), text)
        val written = json.encodeToString(GradeScalesStoreData.serializer(), decoded)
        val reread = json.decodeFromString(GradeScalesStoreData.serializer(), written)

        assertTrue(reread.gradeScales.isEmpty())
        assertEquals(listOf("nan", "huge"), reread.damagedGradeScales.map { it.storedId() })
    }
}
