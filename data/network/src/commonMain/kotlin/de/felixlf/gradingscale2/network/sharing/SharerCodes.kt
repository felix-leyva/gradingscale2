package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** The code an identity shares under, as the server holds it. */
internal class SharerCodes(private val connection: SharedConnection, private val urls: RtdbSharedUrls) {
    /** Null as long as [identity] never shared, and after its code was retired. */
    suspend fun of(identity: SharingIdentity): Either<SharingError, SharerCode?> = either {
        val stored = connection.read(identity, urls.publisher(identity.uid)).bind()
        if (stored == JsonNull) {
            null
        } else {
            ensureNotNull((stored as? JsonPrimitive)?.content?.let(SharerCode::parseOrNull)) { SharingError.Unreadable }
        }
    }
}
