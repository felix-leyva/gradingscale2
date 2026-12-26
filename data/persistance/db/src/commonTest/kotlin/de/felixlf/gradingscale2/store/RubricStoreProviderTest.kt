package de.felixlf.gradingscale2.store

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RubricStoreProviderTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private class RecordingCodec(
        var current: RubricStoreData?,
        var failEncode: Boolean = false,
    ) : Codec<RubricStoreData> {
        var encodeCalls = 0

        override suspend fun encode(value: RubricStoreData?) {
            if (failEncode) throw RuntimeException("QuotaExceededError")
            encodeCalls++
            current = value
        }

        override suspend fun decode(): RubricStoreData? = current
    }

    private val evaluation = StoredEvaluation("ev-1", "r-1", "Exam", classId = "class-1")

    private fun createSut(codec: RecordingCodec) =
        RubricStoreProvider(storeOf(default = RubricStoreData(), codec = codec), testDispatchers) { _, _, _ -> }

    @Test
    fun data_falls_back_to_empty_snapshot_when_store_is_null() = runTest {
        val sut = createSut(RecordingCodec(current = null))
        assertEquals(RubricStoreData(), sut.data.first())
    }

    @Test
    fun update_writes_changed_snapshot_and_emits_it() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)

        val result = sut.update { Some(it.copy(evaluations = persistentListOf(evaluation))) }

        assertEquals(Some(Unit), result)
        assertEquals(1, codec.encodeCalls)
        assertEquals(listOf(evaluation), sut.data.first().evaluations)
    }

    @Test
    fun update_skips_write_but_succeeds_when_transform_returns_same_instance() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)

        assertEquals(Some(Unit), sut.update { Some(it) })
        assertEquals(0, codec.encodeCalls)
    }

    @Test
    fun update_rejects_without_writing_when_transform_returns_None() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)

        assertEquals(None, sut.update { None })
        assertEquals(0, codec.encodeCalls)
        assertEquals(RubricStoreData(), sut.data.first())
    }

    @Test
    fun update_returns_None_on_storage_failure() = runTest {
        val sut = createSut(RecordingCodec(current = RubricStoreData(), failEncode = true))
        assertTrue(sut.update { Some(it.copy(evaluations = persistentListOf(evaluation))) }.isNone())
    }

    @Test
    fun provider_emits_migrated_snapshot_and_first_update_persists_v2() = runTest {
        val codec = RecordingCodec(current = LegacyClassesFixture.legacyData)
        val sut = createSut(codec)

        val emitted = sut.data.first()
        assertEquals(LegacyClassesFixture.expectedRosters, LegacyClassesFixture.rosterIds(emitted))
        assertEquals(0, codec.encodeCalls)

        assertEquals(Some(Unit), sut.update { Some(it) })

        val persisted = assertNotNull(codec.current)
        assertEquals(1, codec.encodeCalls)
        assertTrue(persisted.evaluations.all { it.classId.isNotBlank() })
        assertEquals(LegacyClassesFixture.expectedRosters, LegacyClassesFixture.rosterIds(persisted))
        assertEquals(emitted, sut.data.first())
    }

    @Test
    fun update_rethrows_cancellation_instead_of_mapping_it_to_None() = runTest {
        val sut = createSut(RecordingCodec(current = RubricStoreData()))
        assertFailsWith<CancellationException> {
            sut.update { throw CancellationException("cancelled") }
        }
    }

    @Test
    fun update_with_result_persists_and_returns_the_result() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)

        val result = sut.updateWithResult { current ->
            Some(
                StoreUpdate(current.copy(evaluations = persistentListOf(evaluation)), "deleted"),
            )
        }

        assertEquals(Some("deleted"), result)
        assertEquals(1, codec.encodeCalls)
        assertEquals(listOf(evaluation), sut.data.first().evaluations)
    }

    @Test
    fun update_with_result_on_the_same_instance_returns_the_result_without_writing() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)

        assertEquals(Some(42), sut.updateWithResult { current -> Some(StoreUpdate(current, 42)) })
        assertEquals(0, codec.encodeCalls)
    }

    @Test
    fun update_with_result_rejected_or_failing_is_None() = runTest {
        val codec = RecordingCodec(current = RubricStoreData())
        val sut = createSut(codec)
        assertEquals(None, sut.updateWithResult<String> { None })
        assertEquals(0, codec.encodeCalls)

        codec.failEncode = true
        assertEquals(
            None,
            sut.updateWithResult { current -> Some(StoreUpdate(current.copy(evaluations = persistentListOf(evaluation)), 1)) },
        )
        assertEquals(RubricStoreData(), sut.data.first())
    }
}
