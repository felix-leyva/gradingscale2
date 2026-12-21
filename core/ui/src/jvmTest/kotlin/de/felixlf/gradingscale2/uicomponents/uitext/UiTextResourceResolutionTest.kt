package de.felixlf.gradingscale2.uicomponents.uitext

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_created_copy
import de.felixlf.gradingscale2.core.ui.resources.classes_member_removed
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.uimodel.UiText
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Happy path of resolveString against the real compose resources (commonTest cannot load them): nested UiText
 * arguments are resolved before the outer format, at every level, and plural forms pick the quantity.
 */
class UiTextResourceResolutionTest {

    @Test
    fun nestedUiTextArgument_isResolvedBeforeTheOuterFormat() = runTest {
        val text = uiTextOf(Res.string.classes_member_removed, uiTextOf(Res.string.rubric_criteria_name_missing), "9b")

        assertEquals("Name missing removed from 9b.", text.resolveString())
    }

    @Test
    fun dynamicArgument_isResolvedToItsValue() = runTest {
        val text = uiTextOf(Res.string.classes_member_removed, UiText.Dynamic("Mia Koch"), "9b")

        assertEquals("Mia Koch removed from 9b.", text.resolveString())
    }

    @Test
    fun pluralForms_followTheQuantity_withNestedArguments() = runTest {
        val one = uiTextOf(Res.plurals.classes_created_copy, 1, "10b", 1, UiText.Dynamic("9b"))
        val many = uiTextOf(Res.plurals.classes_created_copy, 6, "10b", 6, uiTextOf(Res.string.rubric_criteria_name_missing))

        assertEquals("“10b” created with 1 student from 9b.", one.resolveString())
        assertEquals("“10b” created with 6 students from Name missing.", many.resolveString())
    }
}
