package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement

/**
 * The stored rubrics as rows. Damaged ones are copied too, so that their evaluations and grades keep their keys. One
 * that rows cannot hold as it is, is skipped whole: copying part of it could make it look valid.
 */
internal object LegacyRubricReader {
    fun read(items: List<JsonElement>): LegacyCopied<LegacyRubric> {
        val rubrics = LegacyItemDecoder.decode(items, DamagedDataKind.RUBRIC, LegacyRubric.serializer())
            .keepIf(DamagedDataKind.RUBRIC, "has a number or a nesting that rows cannot hold", LegacyRubric::id) { it.fitsRows() }
            .keepFirstBy(DamagedDataKind.RUBRIC, LegacyRubric::id, LegacyRubric::id)
        val owners = withOwnCriterionIds(rubrics)
        val refused = refusedByModel(items)
        return LegacyCopied(
            items = withoutStrayParts(owners),
            damagedItems = owners.kept.count { it in refused },
        )
    }

    private fun LegacyRubric.fitsRows(): Boolean =
        allCriteria().all { it.weight.isFinite() } && criteria.all { main -> main.subCriteria.all { it.subCriteria.isEmpty() } }

    private fun refusedByModel(items: List<JsonElement>): Set<LegacyRubric> =
        items
            .filter { LegacyItemDecoder.decodeOrNone(it, Rubric.serializer()).isNone() }
            .mapNotNull { LegacyItemDecoder.decodeOrNone(it, LegacyRubric.serializer()).getOrNull() }
            .toSet()

    /** Criterion ids are a key across all rubrics, so the first rubric keeps them. */
    private fun withOwnCriterionIds(rubrics: LegacyFiltered<LegacyRubric>): LegacyFiltered<LegacyRubric> {
        val ownership = rubrics.kept.fold(LegacyCriterionOwnership()) { ownership, rubric ->
            ownership.claim(rubric.id, rubric.allCriteria().map { it.id })
        }
        val ownerIds = ownership.rubricIds
        return rubrics.keepIf(DamagedDataKind.RUBRIC, "has a taken or blank criterion id", LegacyRubric::id) { it.id in ownerIds }
    }

    private fun withoutStrayParts(rubrics: LegacyFiltered<LegacyRubric>): LegacyFiltered<LegacyRubric> {
        val cleaned = rubrics.kept.map(::cleaned)
        return rubrics
            .copy(kept = cleaned.map { it.row }.toImmutableList())
            .alsoSkipping(cleaned.flatMap { it.skipped })
    }

    /** Descriptors need a criterion of their rubric, and a level id has one row per rubric. */
    private fun cleaned(rubric: LegacyRubric): LegacyRubricRow {
        val criterionIds = rubric.allCriteria().map { it.id }.toSet()
        val descriptors = LegacyFiltered(rubric.descriptors.toImmutableList())
            .keepIf(DamagedDataKind.RUBRIC, "descriptor without its criterion", { rubric.id }) { it.criterionId in criterionIds }
        val levels = LegacyFiltered(rubric.storedLevels().toImmutableList())
            .keepFirstBy(DamagedDataKind.RUBRIC, { rubric.id }, { it.id })
        val row = rubric.copy(descriptors = descriptors.kept).withStoredLevels(levels.kept)
        return LegacyRubricRow(row, descriptors.skipped + levels.skipped)
    }

    private fun LegacyRubric.allCriteria(): List<LegacyCriterion> = criteria.flatMap { main -> listOf(main) + main.subCriteria }
}
