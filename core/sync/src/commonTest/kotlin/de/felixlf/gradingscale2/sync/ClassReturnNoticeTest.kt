package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.NoticeBook
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The return itself is tested on real SQL in `:data:persistance:db`. A missing name must not undo it. */
class ClassReturnNoticeTest {
    private val schoolClass = SyncItem.SchoolClass("k1", "9b", archived = false, sortKey = 1)
    private val exam = SyncItem.Evaluation("e1", "r1", "Exam", "k1", sortKey = 1)
    private val talk = SyncItem.Evaluation("e2", "r1", "Talk", "k1", sortKey = 2)

    private suspend fun told(present: List<SyncItem>, evaluations: List<SyncItem.Evaluation> = listOf(exam, talk)): List<String> {
        val told = mutableListOf<String>()
        val transaction = object : SyncTransaction by ReadingTransaction(pending = emptyList(), present = present) {
            override val relations = EvaluationRelations(evaluations.map { it.key }.toImmutableList())
            override val notices = object : NoticeBook {
                override suspend fun put(notice: NewNotice, deviceId: String?) {
                    told += with(notice as NewNotice.ClassIsBack) { "$className for $evaluationName by $deviceId" }
                }

                override suspend fun settleLevelsGone() = error("not settled")
            }
        }
        ClassReturn(transaction).tell(schoolClass.key, wasDeletedHere = false) { "laptop of ${it.components.first()}" }
        return told
    }

    @Test
    fun names_the_class_and_its_first_evaluation() = runTest {
        assertEquals(listOf("9b for Exam by laptop of e1"), told(listOf(talk, exam, schoolClass)))
    }

    @Test
    fun without_one_of_the_names_there_is_no_notice_and_no_failure() = runTest {
        assertEquals(emptyList(), told(listOf(talk, exam)))
        assertEquals(emptyList(), told(listOf(talk, schoolClass)))
        assertEquals(emptyList(), told(listOf(talk, exam, schoolClass), evaluations = emptyList()))
    }
}
