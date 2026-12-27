package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Pulls of several pages, for the tests of what waits for the last one.

/** More than the 10 s of a pull, and no more than the time between two writes of [ServerAccount]. */
internal const val PAGE_OVERLAP = 20_000L

/** The rows of the seed do not come again, so that the pages hold only what the test writes. */
internal suspend fun PullTestDevice.leaveOverlap() = world.inStore { state.setCursor(account.now + PAGE_OVERLAP) }

/** A pull whose first page does not hold the last write. Returns the state after that page. */
internal suspend fun PullTestDevice.pullInPages(isNews: Boolean = true): Map<String, String> {
    var afterFirstPage = emptyMap<String, String>()
    val transport = PullTransport(world.transport, limit = 2)
    transport.onPageAnswered = { if (it == 2) afterFirstPage = snapshot() }
    assertEquals(isNews, pull(transport = transport).getOrNull())
    assertTrue(transport.pulls.size > 1, "one page only")
    return afterFirstPage
}

/** Stops after the first page. */
internal suspend fun PullTestDevice.pullFirstPageOnly() {
    val transport = PullTransport(world.transport, limit = 2)
    transport.onPageAnswered = { if (it == 1) world.network.dropNextRequest() }
    assertTrue(pull(transport = transport).isLeft())
}

/** Two more rows after what the test has written, so that this is not on the last page. */
internal fun PullTestDevice.fillLastPage() = listOf("x1", "x2").forEach {
    account.put(SyncItem.Student(it, "Filler", sortKey = 30), rev = 1)
}
