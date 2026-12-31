package de.felixlf.gradingscale2.utils

import androidx.compose.ui.text.TextRange
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.settings.ShownDecimals.One
import de.felixlf.gradingscale2.entities.settings.ShownDecimals.Two
import de.felixlf.gradingscale2.entities.settings.ShownDecimals.Whole
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class NumberFieldManagerTest {

    private fun TestScope.field(
        initial: Double?,
        decimals: ShownDecimals = Two,
        isFocused: Boolean = true,
        delay: Long = 0L,
        minimum: Double = 0.01,
        selectAllOnSettle: Boolean = false,
        separator: Char = '.',
        restored: Map<String, List<Any?>>? = null,
    ) = NumberFieldFixture(this, initial, decimals, isFocused, delay, minimum, selectAllOnSettle, separator, restored)

    // Typing

    @Test
    fun `a half can be typed key by key with every option`() = runTest {
        mapOf(Whole to "1", One to "0.5", Two to "0.5").forEach { (decimals, shownAfterwards) ->
            val sut = field(initial = 30.0, decimals = decimals)

            sut.type("0")
            sut.assertShows("0", commits = listOf("0"))
            assertEquals(0.01, sut.number)
            sut.type("0.")
            sut.assertShows("0.", commits = listOf("0", "0."))
            sut.type("0.5")
            sut.assertShows("0.5", commits = listOf("0", "0.", "0.5"))
            assertEquals(0.5, sut.number)

            sut.leave()
            sut.pass(100)
            sut.assertShows(shownAfterwards, commits = listOf("0", "0.", "0.5"))
            assertEquals(0.5, sut.number)
        }
    }

    @Test
    fun `a clamped number stays as typed until the field is left`() = runTest {
        val sut = field(initial = 100.0)

        listOf("1", "15", "150").forEach(sut::type)
        sut.assertShows("150", commits = listOf("1", "15", "150"))
        assertEquals(100.0, sut.number)

        sut.leave()
        sut.pass(100)
        sut.assertShows("100", commits = listOf("1", "15", "150"))
    }

    @Test
    fun `a clamped number the state has already is replaced after leaving too`() = runTest {
        val sut = field(initial = 100.0)

        sut.type("150")
        sut.leave()
        sut.assertShows("150", commits = listOf("150"))
        sut.pass(100)
        sut.assertShows("100", commits = listOf("150"))
    }

    @Test
    fun `a comma is kept while typing and shown afterwards`() = runTest {
        val sut = field(initial = 30.5, separator = ',')
        assertEquals("30,5", sut.text)

        sut.type("7,")
        sut.type("7,255")
        sut.assertShows("7,255", commits = listOf("7,", "7,255"))

        sut.leave()
        sut.pass(100)
        sut.assertShows("7,26", commits = listOf("7,", "7,255"))
        assertEquals(7.255, sut.number)
    }

    @Test
    fun `the caret stays where the teacher left it`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole, delay = 400, selectAllOnSettle = true)
        sut.write("56.67")
        sut.fieldState.edit { selection = TextRange(2) }
        sut.pass(400)

        sut.assertShows("56.67", commits = listOf("56.67"))
        assertEquals(TextRange(2), sut.fieldState.selection)
    }

    @Test
    fun `only the last text of fast typing is sent`() = runTest {
        val sut = field(initial = 30.0, delay = 400)

        sut.write("5")
        sut.pass(399)
        sut.write("56")
        sut.pass(399)
        sut.assertShows("56", commits = emptyList())
        sut.pass(1)
        sut.assertShows("56", commits = listOf("56"))
    }

    @Test
    fun `the shown number typed again counts`() = runTest {
        val sut = field(initial = 1700.0 / 30.0, decimals = Whole)
        assertEquals("57", sut.text)

        sut.write("5")
        sut.write("57")
        sut.assertShows("57", commits = listOf("5", "57"))
        assertEquals(57.0, sut.number)
    }

    @Test
    fun `the shown number typed again counts also when nothing was sent between`() = runTest {
        val sut = field(initial = 1700.0 / 30.0, decimals = Whole, delay = 400)

        sut.write("5")
        sut.write("57")
        sut.pass(400)

        assertEquals(listOf("57"), sut.commits)
        assertEquals(57.0, sut.number)
    }

    // Late answers

    @Test
    fun `an answer to an earlier number leaves the typing alone`() = runTest {
        listOf(true, false).forEach { isSentBeforeTheAnswer ->
            val sut = field(initial = 30.0, delay = 400)
            sut.isAnswering = false
            sut.type("5")
            sut.write("56")
            if (isSentBeforeTheAnswer) sut.pass(400)

            sut.answer(5.0)
            assertEquals("56", sut.text)
            sut.pass(400)
            assertEquals("56", sut.text)
            sut.answer(56.0)
            sut.assertShows("56", commits = listOf("5", "56"))
        }
    }

    @Test
    fun `answers after leaving end on the last number`() = runTest {
        listOf(true, false).forEach { isSentBeforeLeaving ->
            val sut = field(initial = 30.0, decimals = Whole, delay = 400)
            sut.isAnswering = false
            sut.type("5")
            sut.write("56.67")
            if (isSentBeforeLeaving) sut.pass(400)
            sut.leave()
            assertEquals(listOf("5", "56.67"), sut.commits)

            sut.answer(5.0)
            assertEquals("56.67", sut.text)
            sut.answer(56.67)
            sut.pass(1_000)
            sut.assertShows("57", commits = listOf("5", "56.67"))
        }
    }

    @Test
    fun `leaving and an answer in one frame lose nothing that was typed`() = runTest {
        val sut = field(initial = 30.0, delay = 400)
        sut.isAnswering = false
        sut.type("5")
        sut.write("56")

        sut.isFocused = false
        sut.answer(5.0)

        sut.assertShows("56", commits = listOf("5", "56"))
    }

    @Test
    fun `answers merged into the last one are an answer`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole)
        sut.isAnswering = false
        sut.type("5")
        sut.type("56.67")

        sut.answer(56.67)
        sut.assertShows("56.67", commits = listOf("5", "56.67"))
        sut.answer(5.0)
        sut.assertShows("5", commits = listOf("5", "56.67"))
    }

    @Test
    fun `an answer to a field that was left is written at once`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole)
        sut.isAnswering = false
        sut.type("56.67")
        sut.leave()
        assertEquals("56.67", sut.text)

        sut.answer(56.67)
        sut.assertShows("57", commits = listOf("56.67"))
    }

    // Nothing waits for an answer that does not come

    @Test
    fun `a stepper counts right after a refused text`() = runTest {
        val sut = field(initial = 30.0)
        sut.type("abc")
        sut.assertShows("abc", commits = listOf("abc"))

        sut.answer(31.0)
        sut.assertShows("31", commits = listOf("abc"))
    }

    @Test
    fun `a stepper counts right after a number that changed nothing`() = runTest {
        val sut = field(initial = 0.01)
        sut.type("0")
        sut.assertShows("0", commits = listOf("0"))

        sut.answer(1.0)
        assertEquals("1", sut.text)
        sut.answer(0.01)
        sut.assertShows("0.01", commits = listOf("0"))
    }

    @Test
    fun `a stepper counts right after merged answers`() = runTest {
        val sut = field(initial = 30.0)
        sut.isAnswering = false
        sut.type("5")
        sut.type("56")

        // 56 and the step to 57 arrive as one.
        sut.answer(57.0)
        assertEquals("57", sut.text)
        sut.answer(56.0)
        sut.assertShows("56", commits = listOf("5", "56"))
    }

    @Test
    fun `a second after the last commit an earlier number is a real change`() = runTest {
        val sut = field(initial = 30.0)
        sut.isAnswering = false
        sut.type("5")
        sut.pass(900)
        sut.type("56")
        sut.pass(999)
        sut.answer(5.0)
        assertEquals("56", sut.text)

        sut.answer(30.0)
        sut.type("5")
        sut.type("56")
        sut.pass(1_000)
        sut.answer(5.0)
        assertEquals("5", sut.text)
    }

    // Real changes

    @Test
    fun `a real change that looks the same replaces the typed text`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole)
        sut.type("85.5")
        sut.assertShows("85.5", commits = listOf("85.5"))

        sut.answer(86.0)
        assertEquals("86", sut.text)
        sut.leave()
        sut.pass(1_000)
        sut.assertShows("86", commits = listOf("85.5"))
    }

    @Test
    fun `a real change with the very text that was typed makes it the app's`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole, delay = 400)
        sut.write("86")

        sut.answer(85.6)
        sut.pass(1_000)
        sut.leave()
        sut.pass(1_000)

        sut.assertShows("86", commits = emptyList())
        assertEquals(85.6, sut.number)
    }

    @Test
    fun `a real change drops a text that was not sent yet`() = runTest {
        listOf(true, false).forEach { isLeftInTheSameFrame ->
            val sut = field(initial = 30.0, delay = 400)
            sut.write("5")
            sut.isFocused = !isLeftInTheSameFrame

            sut.answer(31.0)
            sut.pass(1_000)
            sut.assertShows("31", commits = emptyList())
        }
    }

    @Test
    fun `a text typed again after a real change is sent again`() = runTest {
        val sut = field(initial = 30.0)
        sut.type("5")
        sut.answer(6.0)
        sut.type("5")

        sut.assertShows("5", commits = listOf("5", "5"))
        assertEquals(5.0, sut.number)
    }

    @Test
    fun `a real change selects the text only in a focused field that asks for it`() = runTest {
        val selecting = field(initial = 30.0, selectAllOnSettle = true)
        selecting.answer(31.5)
        assertEquals(TextRange(0, 4), selecting.fieldState.selection)
        selecting.leave()
        selecting.answer(32.0)
        assertEquals(TextRange(2), selecting.fieldState.selection)

        val plain = field(initial = 30.0)
        plain.answer(31.5)
        assertEquals(TextRange(4), plain.fieldState.selection)
    }

    // Leaving

    @Test
    fun `focusing and leaving sends nothing`() = runTest {
        ShownDecimals.entries.forEach { decimals ->
            listOf(0L, 400L).forEach { delay ->
                val sut = field(initial = 1700.0 / 30.0, decimals = decimals, isFocused = false, delay = delay)
                val shown = sut.text
                sut.focus()
                sut.pass(1_000)
                sut.leave()
                sut.pass(1_000)

                sut.assertShows(shown, commits = emptyList())
                assertEquals(1700.0 / 30.0, sut.number)
            }
        }
    }

    @Test
    fun `focusing again after a rounded answer sends nothing`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole)
        sut.type("56.67")
        sut.leave()
        sut.pass(100)
        sut.focus()
        sut.leave()
        sut.pass(1_000)

        sut.assertShows("57", commits = listOf("56.67"))
        assertEquals(56.67, sut.number)
    }

    @Test
    fun `a text is sent once when the pause after typing and leaving come together`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole, delay = 400)
        sut.write("56.67")
        sut.pass(200)
        sut.leave()
        sut.assertShows("57", commits = listOf("56.67"))
        sut.pass(1_000)

        sut.assertShows("57", commits = listOf("56.67"))
        assertEquals(56.67, sut.number)
    }

    @Test
    fun `a refused text is tried again on leaving and then replaced`() = runTest {
        val sut = field(initial = 30.0)
        sut.type("abc")
        sut.leave()
        sut.pass(99)
        sut.assertShows("abc", commits = listOf("abc", "abc"))
        sut.pass(1)
        sut.assertShows("30", commits = listOf("abc", "abc"))
    }

    @Test
    fun `a blank field gets the fallback on leaving and it is not sent`() = runTest {
        val sut = field(initial = 1700.0 / 30.0, decimals = Whole, delay = 400)
        sut.fallbackOnRefusal = "57"
        sut.type("")
        assertEquals("", sut.text)

        sut.leave()
        assertEquals("57", sut.text)
        sut.pass(1_000)
        sut.assertShows("57", commits = listOf("", ""))
        assertEquals(1700.0 / 30.0, sut.number)
    }

    @Test
    fun `a fallback is not sent when the teacher comes back at once and leaves again`() = runTest {
        val sut = field(initial = 1700.0 / 30.0, decimals = Whole)
        sut.fallbackOnRefusal = "57"
        sut.type("")
        sut.leave()
        sut.focus()
        sut.leave()

        sut.assertShows("57", commits = listOf("", ""))
        assertEquals(1700.0 / 30.0, sut.number)
    }

    @Test
    fun `without an answer the old number is back after a moment`() = runTest {
        val sut = field(initial = 30.0)
        sut.isAnswering = false
        sut.type("5")
        sut.leave()
        sut.pass(99)
        assertEquals("5", sut.text)
        sut.pass(1)
        assertEquals("30", sut.text)

        sut.answer(5.0)
        sut.assertShows("5", commits = listOf("5"))
    }

    @Test
    fun `coming back at once keeps what was typed`() = runTest {
        val sut = field(initial = 30.0, decimals = Whole)
        sut.type("56.67")
        sut.leave()
        sut.pass(50)
        sut.focus()
        sut.pass(1_000)
        sut.assertShows("56.67", commits = listOf("56.67"))
    }

    // No number

    @Test
    fun `the first number replaces the text and sends nothing`() = runTest {
        val untouched = field(initial = null)
        untouched.answer(30.5)
        untouched.pass(1_000)
        untouched.assertShows("30.5", commits = emptyList())

        val typed = field(initial = null, delay = 400)
        typed.write("5")
        typed.answer(30.5)
        typed.pass(1_000)
        typed.leave()
        typed.pass(1_000)
        typed.assertShows("30.5", commits = emptyList())
    }

    @Test
    fun `without a number a text is sent and stays`() = runTest {
        val sut = field(initial = null)
        sut.isAnswering = false
        sut.type("5")
        sut.leave()
        sut.pass(1_000)
        sut.assertShows("5", commits = listOf("5"))

        // Not remembered, so that the rounded text is written as after any other change.
        sut.focus()
        sut.show(Whole)
        sut.answer(5.4)
        sut.assertShows("5", commits = listOf("5"))
        sut.answer(6.4)
        assertEquals("6", sut.text)
    }

    @Test
    fun `losing the number empties the field and sends nothing`() = runTest {
        val sut = field(initial = 30.0, delay = 400)
        sut.write("5")
        sut.answer(null)
        sut.pass(1_000)
        sut.leave()
        sut.pass(1_000)
        sut.assertShows("", commits = emptyList())
    }

    // The setting

    @Test
    fun `other decimals are shown at once unless the teacher is typing`() = runTest {
        val blurred = field(initial = 56.67, isFocused = false)
        blurred.show(Whole)
        blurred.assertShows("57", commits = emptyList())

        val focused = field(initial = 56.67)
        focused.show(One)
        focused.assertShows("56.7", commits = emptyList())

        val typing = field(initial = 30.0)
        typing.type("56.67")
        typing.show(Whole)
        assertEquals("56.67", typing.text)
        typing.leave()
        typing.pass(100)
        typing.assertShows("57", commits = listOf("56.67"))
        typing.show(Two)
        typing.assertShows("56.67", commits = listOf("56.67"))
    }

    // Quick buttons write into the field themselves

    @Test
    fun `a text written from outside that is not to be sent stays unsent`() = runTest {
        val sut = field(initial = 0.01, isFocused = false)
        sut.isSendingAllowed = false
        sut.type("0")
        sut.pass(1_000)
        sut.assertShows("0", commits = listOf("0"))
        assertEquals(0.01, sut.number)

        sut.answer(2.5)
        sut.assertShows("2.5", commits = listOf("0"))
    }

    // Restored texts

    @Test
    fun `a restored text is the app's and gives way to the present one`() = runTest {
        val before = field(initial = 30.0)
        before.type("56.67")
        val saved = before.save()

        val sameSetting = field(initial = 56.67, isFocused = false, restored = saved)
        sameSetting.assertShows("56.67", commits = emptyList())

        val otherSetting = field(initial = 56.67, decimals = Whole, isFocused = false, restored = saved)
        otherSetting.focus()
        otherSetting.leave()
        otherSetting.pass(1_000)
        otherSetting.assertShows("57", commits = emptyList())

        // After the end of the process the calculator starts again with 100 %.
        val otherNumber = field(initial = 100.0, isFocused = false, restored = saved)
        otherNumber.pass(1_000)
        otherNumber.assertShows("100", commits = emptyList())
        assertEquals(100.0, otherNumber.number)
    }
}
