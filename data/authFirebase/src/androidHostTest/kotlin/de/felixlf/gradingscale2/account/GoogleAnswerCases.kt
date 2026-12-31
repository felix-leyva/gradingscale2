package de.felixlf.gradingscale2.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.util.Base64

/** The cases which the pages of the web app run too (`composeApp/web-tests`). */
internal object GoogleAnswerCases {
    private val cases = Json.parseToJsonElement(File(System.getProperty("gradingscale.googleAnswers")).readText()) as JsonObject

    val clientId: String = cases.text("clientId")
    val rawNonce: String = cases.text("rawNonce")
    val nonceHash: String = cases.text("nonceHash")
    val tokens: List<JsonObject> = cases.objects("tokens")
    val unreadableTokens: List<JsonObject> = cases.objects("unreadableTokens")
    val answers: List<JsonObject> = cases.objects("answers")

    fun tokenWith(claims: JsonElement): String =
        "e30.${Base64.getUrlEncoder().withoutPadding().encodeToString(claims.toString().encodeToByteArray())}.s"

    /** A token as Google answers to an attempt with this [nonceHash]. */
    fun emailOnlyToken(nonceHash: String): String {
        val claims = tokens.first { it.text("what") == "the email only" }.getValue("claims") as JsonObject
        return tokenWith(JsonObject(claims + ("nonce" to JsonPrimitive(nonceHash))))
    }

    private fun JsonObject.objects(name: String) = (getValue(name) as JsonArray).map { it as JsonObject }.also { check(it.isNotEmpty()) }
}

internal fun JsonObject.textOrNull(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.text(name: String): String = checkNotNull(textOrNull(name)) { name }
