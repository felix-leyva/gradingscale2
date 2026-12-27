package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement

/** The rules of `p1`-`p3`: what any row may name, and for a living row its collection's parents, of its key and alive. */
internal object FakeParentRule {
    private const val KEY_LIMIT = 768
    private val fields = listOf("p1", "p2", "p3")
    private val rowKey = Regex("[A-Za-z0-9_!~-]+")

    /** Also asked of a tombstone, whose parents nothing has to look up. */
    fun namesKeys(batch: FakeBatch, key: String): Boolean =
        fields.map { batch.new("rows/$key/$it") }.all { !FakeValues.exists(it) || isKey(it) }

    /** For a row which [namesKeys]. */
    fun allows(batch: FakeBatch, key: String): Boolean {
        val parents = fields.map { FakeValues.string(batch.new("rows/$key/$it")) }
        return parents.filterNotNull().all { lives(batch, it) } && areOfTheKey(key, parents)
    }

    private fun isKey(value: JsonElement): Boolean =
        FakeValues.string(value).let { it != null && it.length <= KEY_LIMIT && rowKey.matches(it) }

    private fun lives(batch: FakeBatch, parent: String): Boolean =
        FakeValues.exists(batch.new("rows/$parent")) && !FakeValues.exists(batch.new("rows/$parent/deletedAt"))

    private fun areOfTheKey(key: String, parents: List<String?>): Boolean {
        val ids = key.split('~').drop(1)
        return when (key.substringBefore('~')) {
            "grades" -> isIn("gradeScales", parents[0])
            "evaluations" -> isIn("rubrics", parents[0]) && isIn("classes", parents[1])
            "classMembers" -> parents.take(2) == listOf("classes~${ids[0]}", "students~${ids[1]}")
            "rosterRows" -> parents.take(2) == listOf("evaluations~${ids[0]}", "students~${ids[1]}")
            "criterionGrades" ->
                parents == listOf("rosterRows~${ids[0]}~${ids[1]}", "evaluations~${ids[0]}", "students~${ids[1]}")
            else -> true
        }
    }

    private fun isIn(collection: String, parent: String?): Boolean = parent?.startsWith("$collection~") == true
}
