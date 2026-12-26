package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class WeightedGradesStoreProviderTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private class InMemoryCodec : Codec<WeightedGradesStoreData> {
        private var current: WeightedGradesStoreData? = null

        override suspend fun encode(value: WeightedGradesStoreData?) {
            current = value
        }

        override suspend fun decode(): WeightedGradesStoreData? = current
    }

    @Test
    fun editing_an_entry_keeps_its_place() = runTest {
        val sut = WeightedGradesStoreProvider(storeOf(codec = InMemoryCodec()), testDispatchers)
        val entries = listOf("m", "z", "a").map { WeightedGrade(percentage = 0.5, weight = 1.0, uuid = it) }
        val edited = WeightedGrade(percentage = 0.9, weight = 2.0, uuid = "m")
        entries.forEach { sut.upsertWeightedGrade(it) }

        sut.upsertWeightedGrade(edited)

        assertEquals(listOf(edited) + entries.drop(1), sut.getAllWeightedGrades().first())
    }
}
