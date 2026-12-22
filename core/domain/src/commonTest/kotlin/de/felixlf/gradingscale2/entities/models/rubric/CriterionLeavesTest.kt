package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class CriterionLeavesTest {
    private val range = Criterion(id = "range", name = "Range", weight = 0.6)
    private val accents = Criterion(id = "accents", name = "Accents", weight = 0.4)
    private val vocabulary = Criterion(id = "vocab", name = "Vocabulary", weight = 0.5, subCriteria = persistentListOf(range, accents))
    private val execution = Criterion(id = "exec", name = "Execution", weight = 0.3)
    private val fluency = Criterion(id = "fluency", name = "Fluency", weight = 0.2)

    @Test
    fun leaves_ofNoCriteria_isEmpty() = assertEquals(persistentListOf(), emptyList<Criterion>().leaves())

    @Test
    fun leaves_ofMainWithoutSubs_isTheMainItself() = assertEquals(listOf(execution), execution.leaves())

    @Test
    fun leaves_ofMainWithSubs_areTheSubsWithoutTheMain() = assertEquals(listOf(range, accents), vocabulary.leaves())

    @Test
    fun leaves_ofMixedTree_keepRubricOrder() =
        assertEquals(listOf(execution, range, accents, fluency), listOf(execution, vocabulary, fluency).leaves())
}
