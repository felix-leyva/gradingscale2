package de.felixlf.gradingscale2.uicomponents.date

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.date_day_long_month_year
import de.felixlf.gradingscale2.core.ui.resources.date_day_month
import de.felixlf.gradingscale2.core.ui.resources.date_day_month_year
import de.felixlf.gradingscale2.core.ui.resources.shared_full_months
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/*
 * The order and punctuation of a date differ between the languages, so each comes from a pattern of the strings. All are
 * null until the names of the months are read: they load a frame late on web.
 */

/** "12 Dec". */
@Composable
fun dayAndMonthText(millis: Long): String? = calendarDay(millis, Res.array.shared_months)
    ?.let { stringResource(Res.string.date_day_month, it.day, it.month) }

/** "12 Dec 2026". */
@Composable
fun shortDateText(millis: Long): String? = calendarDay(millis, Res.array.shared_months)
    ?.let { stringResource(Res.string.date_day_month_year, it.day, it.month, it.year) }

/** "12 December 2026". */
@Composable
fun longDateText(millis: Long): String? = calendarDay(millis, Res.array.shared_full_months)
    ?.let { stringResource(Res.string.date_day_long_month_year, it.day, it.month, it.year) }

@Composable
private fun calendarDay(millis: Long, monthNames: StringArrayResource): CalendarDay? {
    val months = stringArrayResource(monthNames)
    return months.takeIf { it.isNotEmpty() }?.let { CalendarDay.of(millis, it) }
}
