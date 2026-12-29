package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedAnswers
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import kotlinx.collections.immutable.ImmutableList
import kotlin.time.Clock
import kotlin.time.TimeSource

/** `SharedCatalog` over the Realtime Database REST interface (sharing §3 in the design repository). */
internal class RtdbSharedCatalog(
    client: HttpClient,
    databaseUrl: String,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
    timeSource: TimeSource = TimeSource.Monotonic,
    now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : SharedCatalog {
    private val urls = RtdbSharedUrls(databaseUrl)
    private val connection = SharedConnection(SharedRest(client), urls, SharingIdentities(accounts, anonymous))
    private val publishing = SharedPublishing(connection, urls, RecentPublish(timeSource, now), SharerCodes(connection, urls))
    private val removal = SharedRemoval(connection, urls)
    private val ownList = SharedOwnList(connection, urls)
    private val reporting = SharedReporting(connection, urls)

    override suspend fun publish(share: NewShare): Either<SharingError, PublishedShare> = publishing.publish(share)

    override suspend fun remove(id: ShareId): Either<SharingError, Unit> = either {
        removal.remove(connection.writer().bind().identity, id).bind()
    }

    override suspend fun search(type: SharedType, country: String): Either<SharingError, ImmutableList<SharedEntry>> = either {
        ensure(SharedRequests.isCountry(country)) { SharingError.Invalid(ShareProblem.Country) }
        val answer = connection.publicRead(urls.index(type)) {
            parameter("orderBy", "\"country\"")
            parameter("equalTo", "\"$country\"")
        }.bind()
        SharedAnswers.entries(type, answer)
    }

    override suspend fun item(id: ShareId): Either<SharingError, SharedItem> = either {
        SharedAnswers.item(id, connection.publicRead(urls.item(id)).bind()).bind()
    }

    override suspend fun mine(): Either<SharingError, ImmutableList<OwnShare>> = ownList.mine()

    override suspend fun report(id: ShareId, reason: ReportReason): Either<SharingError, ReportReceipt> = reporting.report(id, reason)

    override suspend fun reportPerson(id: ShareId, by: SharerCode, reason: ReportReason): Either<SharingError, ReportReceipt> =
        reporting.reportPerson(id, by, reason)
}
