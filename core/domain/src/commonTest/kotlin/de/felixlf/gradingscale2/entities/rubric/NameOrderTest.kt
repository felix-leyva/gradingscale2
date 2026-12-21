package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NameOrderTest {

    private fun sorted(vararg names: String) = names.sortedWith(NameOrder)

    @Test
    fun name_order_german_numeric_stable() {
        assertEquals(
            listOf("Anna", "anna", "Arger", "Ärger", "Ben", "Max 2", "Max 10", "Otto", "Özil", "Sahin", "Şahin", "Zoe"),
            sorted("Zoe", "Özil", "anna", "Max 10", "Ärger", "Otto", "Anna", "Max 2", "Şahin", "Arger", "Sahin", "Ben"),
        )
    }

    @Test
    fun numbers_compare_by_value() {
        assertTrue(NameOrder.compare("Max 2", "Max 10") < 0)
        assertTrue(NameOrder.compare("Max 10", "Max 2") > 0)
        assertTrue(NameOrder.compare("9b", "10a") < 0)
        assertTrue(NameOrder.compare("Max 12", "Max 21") < 0)
        assertTrue(NameOrder.compare("Max 3", "Max a") < 0, "digits before letters")
        assertTrue(NameOrder.compare("Max a", "Max 10") > 0, "a letter is never compared as a number")
        assertTrue(NameOrder.compare("Max 10", "Max a") < 0)
        assertTrue(NameOrder.compare("Kurs 9", "Kurs 10") < 0, "9 is a digit")
        assertTrue(NameOrder.compare("Kurs 012", "Kurs 9") > 0, "0 is a digit")
        assertTrue(NameOrder.compare("Kurs -", "Kurs 0") < 0, "punctuation below 0 is no digit")
        assertTrue(NameOrder.compare("Kurs :", "Kurs 10") > 0, "punctuation above 9 is no digit")
        assertTrue(NameOrder.compare("Raum 12 b", "Raum 21 a") < 0, "equal-length numbers compare by value first")
        assertEquals(listOf("Max 007", "Max 7", "Max 8"), sorted("Max 8", "Max 7", "Max 007"), "equal values fall back to the text")
        assertTrue(NameOrder.compare("Kurs 99999999999999999999", "Kurs 100000000000000000000") < 0, "longer than Long")
    }

    @Test
    fun folded_letters_tie_then_lower_then_raw() {
        assertTrue(NameOrder.compare("Arger", "Ärger") < 0)
        assertTrue(NameOrder.compare("Ärger", "Arger") > 0)
        assertTrue(NameOrder.compare("Ärger", "Azur") < 0, "Ä sorts as A, not after Z")
        assertTrue(NameOrder.compare("Tim Krüger", "tim krüger") < 0)
        assertTrue(NameOrder.compare("Bär", "bar") > 0, "the accent decides before the case")
        assertTrue(NameOrder.compare("bar", "Bär") < 0)
        assertTrue(NameOrder.compare("tim krüger", "Tim Krüger") > 0)
        assertTrue(NameOrder.compare("Strasse", "Straße") < 0, "ß folds to ss, then the lower key decides")
        assertTrue(NameOrder.compare("Straße", "Strauß") < 0)
        assertEquals(0, NameOrder.compare("Anna", "Anna"))
        assertEquals(
            listOf("Ana", "Çelik", "Émile", "Íñigo", "Łukasz", "Ñandú", "Øystein", "Úrsula", "Ýmir", "Yusuf", "Zeynep"),
            sorted("Zeynep", "Yusuf", "Ýmir", "Úrsula", "Øystein", "Ñandú", "Łukasz", "Íñigo", "Émile", "Çelik", "Ana"),
        )
        assertEquals(listOf("Ilgaz", "Işık", "Ivo"), sorted("Ivo", "Işık", "Ilgaz"))
        assertEquals(listOf("Doğan", "Dogu"), sorted("Dogu", "Doğan"))
        assertEquals(listOf("Àlex", "Alfa", "Ãngela", "Åsa"), sorted("Åsa", "Ãngela", "Alfa", "Àlex"))
    }

    @Test
    fun trimmed_and_empty() {
        assertEquals(listOf("", " ", "A"), sorted("A", " ", ""))
        assertTrue(NameOrder.compare("  Ben", "Anna") > 0, "leading spaces are ignored for the order")
        assertTrue(NameOrder.compare(" Anna", "Anna") < 0, "raw text breaks the tie")
        assertTrue(NameOrder.compare("Ann", "Anna") < 0, "prefix first")
        assertTrue(NameOrder.compare("Anna", "Ann") > 0)
    }

    @Test
    fun equal_names_keep_input_order() {
        data class Named(val id: String, val name: String)
        val input = listOf(Named("old", "Anna"), Named("b", "Ben"), Named("new", "Anna"))

        assertEquals(listOf("old", "new", "b"), input.sortedWith(compareBy(NameOrder) { it.name }).map { it.id })
    }
}
