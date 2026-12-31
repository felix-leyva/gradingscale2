package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ExampleSearchFilterTest {
    private fun example(order: Int, name: String) = ExampleRubric(order, name, persistentListOf(), persistentListOf())

    private val text = example(1, "Argumentierender Text")
    private val oral = example(2, "Mündliche Präsentation")
    private val list = ExampleListState.Loaded(persistentListOf(text, oral))

    @Test
    fun everyWordHasToBeInTheName_withoutCaseAndAccents() {
        assertEquals(ExampleListState.Loaded(persistentListOf(oral)), list.matching("prasentation  MUND"))
        assertEquals(ExampleListState.Empty, list.matching("mündliche text"))
    }

    @Test
    fun aBlankSearchKeepsAllInTheirOrder() = assertEquals(list, list.matching("  "))

    @Test
    fun noneLeft_isEmpty() = assertEquals(ExampleListState.Empty, list.matching("zzz"))

    @Test
    fun whatIsNotKnownYet_staysAsItIs() =
        listOf(ExampleListState.Loading, ExampleListState.Failed, ExampleListState.Empty).forEach { assertEquals(it, it.matching("zzz")) }
}
