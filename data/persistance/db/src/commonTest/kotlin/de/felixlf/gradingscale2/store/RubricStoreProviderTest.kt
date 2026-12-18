package de.felixlf.gradingscale2.store

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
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

    private val evaluation = Evaluation("ev-1", "r-1", "Exam")

    private fun createSut(codec: RecordingCodec) =
        RubricStoreProvider(storeOf(default = RubricStoreData(), codec = codec), testDispatchers)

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
    fun update_rethrows_cancellation_instead_of_mapping_it_to_None() = runTest {
        val sut = createSut(RecordingCodec(current = RubricStoreData()))
        assertFailsWith<CancellationException> {
            sut.update { throw CancellationException("cancelled") }
        }
    }
}
