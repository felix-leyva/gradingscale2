package de.felixlf.gradingscale2.entities.sharing

import kotlin.io.encoding.Base64
import kotlin.jvm.JvmInline
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** A random UUID as 22 characters of base64url: the key on the server and the code of a later link. */
@JvmInline
value class ShareId private constructor(val value: String) {
    companion object {
        private val format = Regex("[A-Za-z0-9_-]{22}")
        private val encoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

        @OptIn(ExperimentalUuidApi::class)
        fun random(): ShareId = ShareId(encoding.encode(Uuid.random().toByteArray()))

        fun parseOrNull(code: String): ShareId? = code.takeIf(format::matches)?.let(::ShareId)
    }
}
