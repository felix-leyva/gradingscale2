package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.uicomponents.classText
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ClassTextTest {
    @Test
    fun aNameWithoutTheWord_getsIt() = assertShown("9b", "Class 9b")

    @Test
    fun aNameThatOnlyStartsLikeTheWord_getsIt() = assertShown("Classics 9", "Class Classics 9")

    @Test
    fun aNameThatStartsWithTheWord_staysAsTyped() = assertShown("Class 8B", "Class 8B")

    @Test
    fun aNameThatEndsWithTheWord_staysAsTyped() = assertShown("Chemistry class", "Chemistry class")

    @Test
    fun theWordJoinedByAHyphen_countsToo() = assertShown("class-8B", "class-8B")

    private fun assertShown(className: String, shown: String) = runComposeUiTest {
        setContent { Text(classText(className).orEmpty()) }

        waitForIdle()
        onNodeWithText(shown).assertExists()
    }
}
