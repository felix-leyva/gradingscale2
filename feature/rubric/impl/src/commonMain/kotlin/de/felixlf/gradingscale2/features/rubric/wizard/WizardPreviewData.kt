package de.felixlf.gradingscale2.features.rubric.wizard

import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricSession
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIStateBuilder
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.components.share.GradeSharePreviewData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** The board's "Oral exam, year 9" on the shipped scales, for previews and renders only. */
internal object WizardPreviewData {
    val scales: ImmutableList<GradeScale> = persistentListOf(LevelsPreviewData.grundschule, LevelsPreviewData.kmk, LevelsPreviewData.sep)

    const val NAME = "Oral exam, year 9"
    private const val SUBJECT = "Spanish"

    /** Board texts per leaf, best level first (WizardDesktopDesc). */
    private val boardTexts: Map<String, List<String>> = mapOf(
        "range" to listOf(
            "Wide, precise, topic-specific vocabulary", "Broad vocabulary, few gaps", "Adequate vocabulary, some repetition",
            "Basic vocabulary, noticeable gaps", "Very limited, frequent word searching", "Vocabulary insufficient to communicate",
        ),
        "word-choice" to listOf(
            "Words always used correctly", "Rare wrong word choices", "Some wrong choices, meaning clear",
            "Frequent wrong choices, meaning mostly clear", "Wrong choices often obscure meaning", "Meaning cannot be understood",
        ),
        "accents" to listOf(
            "No accent errors", "Some slight errors", "Several errors, none change meaning",
            "Many errors, a few change meaning", "Accents mostly missing or wrong", "Accents not used",
        ),
        "conjugation" to listOf(
            "All tenses and persons correct", "Slips in irregular verbs only", "Regular forms correct, irregular often wrong",
            "Errors in regular forms too", "Mostly infinitives or wrong person", "No correct conjugated forms",
        ),
        "structure" to listOf(
            "Complex sentences, correct word order", "Some complex sentences, minor slips", "Simple sentences, mostly correct",
            "Simple sentences with frequent errors",
        ),
        "execution" to listOf(
            "Fluent, natural, task fully covered", "Fluent with short pauses, task covered", "Some hesitation, task mostly covered",
            "Halting, task partly covered", "Long pauses, task barely addressed", "Task not addressed",
        ),
    )

    val oralExamCriteria: PersistentList<Criterion> = GradeSharePreviewData.oralExamCriteria

    /** One state per step; descriptors follow the board (34 of 36 written on Grundschule). */
    fun state(
        step: WizardStep,
        name: String = NAME,
        subject: String = SUBJECT,
        gradeScale: GradeScale = LevelsPreviewData.grundschule,
        levels: LevelsDraft = LevelsDraft(),
        criteria: PersistentList<Criterion> = oralExamCriteria,
        allDescriptorsWritten: Boolean = false,
        withDescriptors: Boolean = true,
        isLeaveDialogOpen: Boolean = false,
        scales: ImmutableList<GradeScale>? = this.scales,
    ): CreateRubricUIState {
        val baseDraft = RubricDraft.Empty
            .withBasics(name = name, subject = subject)
            .withCriteria(criteria)
            .copy(levels = levels)
            .let { it.copy(rubric = it.rubric.copy(gradeScaleId = gradeScale.id)) }
        val descriptors = if (withDescriptors) boardDescriptors(baseDraft, gradeScale, allDescriptorsWritten) else persistentListOf()
        val session = CreateRubricSession.Initial.copy(
            draft = baseDraft.copy(rubric = baseDraft.rubric.copy(descriptors = descriptors)),
            step = step,
            isLeaveDialogOpen = isLeaveDialogOpen,
        )
        return CreateRubricUIStateBuilder.build(session, scales, lastSelectedId = null)
    }

    /** The rubric was written for Grundschule, which no longer exists. */
    fun scaleDeleted(): CreateRubricUIState = state(
        step = WizardStep.Basics,
        scales = scales.filterNot { it.id == LevelsPreviewData.grundschule.id }.toImmutableList(),
    )

    private fun boardDescriptors(draft: RubricDraft, gradeScale: GradeScale, complete: Boolean): PersistentList<Descriptor> {
        val levels = draft.activeLevels(gradeScale)
        return draft.rubric.leafCriterionIds.flatMap { leafId ->
            val texts = boardTexts[leafId].orEmpty()
            levels.mapIndexedNotNull { index, level ->
                val text = texts.getOrNull(index) ?: if (complete) "Written for ${level.name}" else null
                text?.let { Descriptor(rubricId = "", criterionId = leafId, levelKey = level.key, text = it) }
            }
        }.toPersistentList()
    }
}
