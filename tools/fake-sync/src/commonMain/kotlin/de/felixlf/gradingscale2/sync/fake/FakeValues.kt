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

    fun isText(value: JsonElement?, limit: Int): Boolean = string(value).let { it != null && it.length <= limit }

    fun isWhole(value: JsonElement?): Boolean = double(value).let { it != null && it % 1.0 == 0.0 }

    fun isNumber(value: JsonElement?): Boolean = double(value) != null

    fun isBoolean(value: JsonElement?): Boolean = boolean(value) != null

    fun isTrue(value: JsonElement?): Boolean = boolean(value) == true

    fun isFalse(value: JsonElement?): Boolean = boolean(value) == false

    private fun boolean(value: JsonElement?): Boolean? = (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull

    private fun number(value: JsonElement?): JsonPrimitive? = (value as? JsonPrimitive)?.takeUnless { it.isString }
}
