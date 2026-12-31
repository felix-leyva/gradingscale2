package de.felixlf.gradingscale2.uicomponents.date

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.date_day_long_month_year
import de.felixlf.gradingscale2.core.ui.resources.date_day_month
import de.felixlf.gradingscale2.core.ui.resources.date_day_month_year
import de.felixlf.gradingscale2.core.ui.resources.shared_full_months
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The dates as a teacher reads them, for 12 December 2026. */
class DatePatternsTest {
    private val deviceLocale = Locale.getDefault()

    @AfterTest
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    @Test
    fun english() = assertEquals(listOf("12 Dec", "12 Dec 2026", "12 December 2026"), datesIn("en"))

    @Test
    fun german() = assertEquals(listOf("12. Dez.", "12. Dez. 2026", "12. Dezember 2026"), datesIn("de"))

    @Test
    fun spanish() = assertEquals(listOf("12 dic", "12 dic 2026", "12 de diciembre de 2026"), datesIn("es"))

    private fun datesIn(language: String): List<String> = runBlocking {
        Locale.setDefault(Locale.forLanguageTag(language))
        listOf(
            date(Res.string.date_day_month, Res.array.shared_months),
            date(Res.string.date_day_month_year, Res.array.shared_months),
            date(Res.string.date_day_long_month_year, Res.array.shared_full_months),
        )
    }

    /** A pattern without a year ignores it. */
    private suspend fun date(pattern: StringResource, monthNames: StringArrayResource): String {
        val day = CalendarDay.of(1_797_033_600_000, getStringArray(monthNames))
        return getString(pattern, day.day, day.month, day.year)
    }
}
