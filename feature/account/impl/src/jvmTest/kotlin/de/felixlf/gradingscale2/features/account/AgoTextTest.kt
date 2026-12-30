package de.felixlf.gradingscale2.features.account

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.features.account.common.agoText
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The relative times of the panel and of the first sync, at their borders. */
@OptIn(ExperimentalTestApi::class)
class AgoTextTest {
    @Test
    fun eachUnitStartsWhereItIsFull() {
        listOf(
            (-30).seconds to "moments ago",
            59.seconds to "moments ago",
            60.seconds to "1 minute ago",
            59.minutes to "59 minutes ago",
            60.minutes to "1 hour ago",
            23.hours to "23 hours ago",
            24.hours to "1 day ago",
            48.hours to "2 days ago",
        ).forEach { (duration, expected) ->
            runComposeUiTest {
                setContent { Text(agoText(duration)) }

                onNodeWithText(expected).assertExists()
            }
        }
    }
}
