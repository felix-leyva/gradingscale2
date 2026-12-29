package de.felixlf.gradingscale2.network.sharing

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareMeta
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Duration.Companion.seconds

const val TEACHER = "teacher"
const val COLLEAGUE = "colleague"
const val VISITOR = "visitor"

/** One test on a fresh server. A "device" is a catalogue of its own, with its own memory of what it published. */
class SharedContractSession(val server: SharedTestServer) {
    val teacher = device(SharingTestAccounts.signedIn(TEACHER))
    val colleague = device(SharingTestAccounts.signedIn(COLLEAGUE))
    val visitor = device(SharingTestAccounts.signedOut())

    fun device(accounts: AccountService, anonymous: AuthTokenProvider = SharingTestTokens(VISITOR)): SharedCatalog =
        RtdbSharedCatalog(server.client, server.databaseUrl, accounts, anonymous)

    suspend fun SharedCatalog.published(share: NewShare): PublishedShare = publish(share).getOrElse { error("publish: $it") }

    suspend fun exists(path: String): Boolean = server.read("shared/v1/$path") != JsonNull

    suspend fun switch(name: String, on: Boolean) = server.write("config/sharing/$name", JsonPrimitive(on))

    suspend fun demandRules(version: JsonElement) = server.write("config/sharing/termsVersion", version)

    /** The code [uid] shares under, as an admin sees it. */
    suspend fun codeOf(uid: String): SharerCode? =
        (server.read("shared/v1/publishers/$uid") as? JsonPrimitive)?.content?.let(SharerCode::parseOrNull)

    /** So that the 30 s limit of an earlier publish is not what refuses the next one. */
    suspend fun allowPublish(uid: String) = server.write("shared/v1/rate/$uid", JsonNull)

    companion object {
        val scale = GradeScale(
            id = "scale-1",
            gradeScaleName = "Deutschland 1–6",
            totalPoints = 100.0,
            grades = persistentListOf(Grade("1", 0.875, "scale-1", "Deutschland 1–6", "grade-1")),
        )

        val rubric = Rubric(
            id = "rubric-1",
            name = "Oral exam",
            gradeScaleId = "scale-1",
            criteria = persistentListOf(Criterion("c-1", "Fluency", 1.0)),
            descriptors = persistentListOf(Descriptor("rubric-1", "c-1", "grade-1", "Speaks freely")),
        )

        fun share(
            id: ShareId = ShareId.random(),
            content: SharedContent = SharedContent.RubricWithScale(rubric, scale),
            country: String = "DE",
        ) = NewShare(
            id,
            ShareMeta(country = country, name = "Oral exam", language = "de", city = "München", subject = "English", sharedBy = "Ms K"),
            content,
        )
    }
}

/** On a real dispatcher: virtual time would fire timeouts while real I/O is still under way. */
fun sharedContract(server: suspend () -> SharedTestServer, test: suspend SharedContractSession.() -> Unit) = runTest {
    withContext(Dispatchers.Default) {
        withTimeout(60.seconds) { SharedContractSession(server()).test() }
    }
}
