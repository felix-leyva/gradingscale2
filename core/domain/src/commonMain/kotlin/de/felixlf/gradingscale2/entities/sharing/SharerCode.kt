package de.felixlf.gradingscale2.entities.sharing

import kotlin.io.encoding.Base64
import kotlin.jvm.JvmInline
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** What shares can be blocked and reported by: random, one per identity, neither the uid nor a name. */
@JvmInline
value class SharerCode private constructor(val value: String) {
    companion object {
        private val format = Regex("[A-Za-z0-9_-]{22}")
        private val encoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

        @OptIn(ExperimentalUuidApi::class)
        fun random(): SharerCode = SharerCode(encoding.encode(Uuid.random().toByteArray()))

        fun parseOrNull(code: String): SharerCode? = code.takeIf(format::matches)?.let(::SharerCode)
    }
}
