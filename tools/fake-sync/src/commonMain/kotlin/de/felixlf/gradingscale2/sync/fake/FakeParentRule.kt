package de.felixlf.gradingscale2.sync.fake

/** The rule of `p1`-`p3` of a living row: its collection's parents are named, fit its key and live. */
internal object FakeParentRule {
    private val fields = listOf("p1", "p2", "p3")
    private val rowKey = Regex("[A-Za-z0-9_!~-]+")

    fun allows(batch: FakeBatch, key: String): Boolean {
        val named = fields.map { batch.new("rows/$key/$it") }
        val parents = named.map { FakeValues.string(it) }
        return named.zip(parents).all { (value, parent) -> !FakeValues.exists(value) || (parent != null && lives(batch, parent)) } &&
            areOfTheKey(key, parents)
    }

    private fun lives(batch: FakeBatch, parent: String): Boolean = rowKey.matches(parent) &&
        FakeValues.exists(batch.new("rows/$parent")) &&
        !FakeValues.exists(batch.new("rows/$parent/deletedAt"))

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
