package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_deleted_with_subs_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Resource-backed resolution needs loaded compose resources (not in commonTest); the renders cover it. */
class UiTextTest {
    private object UnknownUiText : UiText

    @Test
    fun dynamic_resolvesToValue() = runTest {
        assertEquals("9b", UiText.Dynamic("9b").resolveString())
        assertEquals("", UiText.Dynamic("").resolveString())
    }

    @Test
    fun uiTextOf_string_keepsResourceAndArgsInOrder() {
        val nested = UiText.Dynamic("Name missing")

        val text = uiTextOf(Res.string.rubric_criteria_deleted_snackbar, "a", 2, nested)

        assertEquals(ComposeUiText(Res.string.rubric_criteria_deleted_snackbar, persistentListOf("a", 2, nested)), text)
    }

    @Test
    fun uiTextOf_withoutArgs_hasEmptyArgs() {
        assertEquals(ComposeUiText(Res.string.rubric_criteria_undo), uiTextOf(Res.string.rubric_criteria_undo))
    }

    @Test
    fun uiTextOf_plural_keepsQuantitySeparateFromArgs() {
        val text = uiTextOf(Res.plurals.rubric_criteria_deleted_with_subs_snackbar, 6, "Grammar", 6)

        assertEquals(
            ComposePluralUiText(Res.plurals.rubric_criteria_deleted_with_subs_snackbar, 6, persistentListOf("Grammar", 6)),
            text,
        )
    }

    @Test
    fun resolveString_unknownImplementation_failsNamingTheType() = runTest {
        val error = assertFailsWith<IllegalStateException> { UnknownUiText.resolveString() }

        assertTrue(error.message.orEmpty().contains("UnknownUiText"), error.message)
    }

    @Test
    fun resolveString_unknownNestedArgument_failsBeforeLoadingTheResource() = runTest {
        val outer = uiTextOf(Res.string.rubric_criteria_deleted_snackbar, UnknownUiText)

        val error = assertFailsWith<IllegalStateException> { outer.resolveString() }

        assertTrue(error.message.orEmpty().contains("UnknownUiText"), error.message)
    }

    @Test
    fun resolveString_unknownNestedPluralArgument_failsBeforeLoadingTheResource() = runTest {
        val outer = uiTextOf(Res.plurals.rubric_criteria_deleted_with_subs_snackbar, 2, UnknownUiText, 2)

        val error = assertFailsWith<IllegalStateException> { outer.resolveString() }

        assertTrue(error.message.orEmpty().contains("UnknownUiText"), error.message)
    }
}
