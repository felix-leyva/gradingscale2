package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.RubricStoreProvider
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import de.felixlf.gradingscale2.testfixtures.ClassesDaosContract
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** The shared classes contract against the KStore backend (web). */
internal class ClassesWebDaosTest : ClassesDaosContract() {
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private class InMemoryCodec : Codec<RubricStoreData> {
        private var current: RubricStoreData? = null

        override suspend fun encode(value: RubricStoreData?) {
            current = value
        }

        override suspend fun decode(): RubricStoreData? = current
    }

    override suspend fun createDaos(): ClassesDaos {
        val provider = RubricStoreProvider(storeOf(codec = InMemoryCodec(), default = RubricStoreData()), dispatchers)
        return ClassesDaos(
            rubricDao = RubricDaoStoreImpl(provider),
            evaluationDao = EvaluationDaoStoreImpl(provider),
            gradeDao = CriterionGradeDaoStoreImpl(provider),
            studentDao = StudentDaoStoreImpl(provider),
            classDao = SchoolClassDaoStoreImpl(provider),
            transitionalDao = TransitionalEvaluationClassDaoStoreImpl(provider),
        )
    }
}
