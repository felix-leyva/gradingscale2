package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** The values as the rules see them: a string is not a number. */
internal object FakeValues {
    fun exists(value: JsonElement?): Boolean = value != null && value !is JsonNull

    fun long(value: JsonElement?): Long? = number(value)?.longOrNull

    fun double(value: JsonElement?): Double? = number(value)?.doubleOrNull

    fun string(value: JsonElement?): String? = (value as? JsonPrimitive)?.takeIf { it.isString }?.content

    fun isFalse(value: JsonElement?): Boolean = (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull == false

    private fun number(value: JsonElement?): JsonPrimitive? = (value as? JsonPrimitive)?.takeUnless { it.isString }
}
