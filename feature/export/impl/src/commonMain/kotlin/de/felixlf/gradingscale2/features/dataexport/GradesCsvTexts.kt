package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_class
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_complete
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_evaluation
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_grade
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_graded_criteria
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_in_progress
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_left_class
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_not_calculated
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_not_started
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_percent
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_rubric
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_status
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_student
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_subject
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_total_criteria
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_unreadable
import de.felixlf.gradingscale2.core.ui.resources.data_export_csv_yes
import de.felixlf.gradingscale2.entities.features.export.GradesCsvTexts
import org.jetbrains.compose.resources.stringResource

/** Every word of the CSV in the language of the app. */
@Composable
internal fun gradesCsvTexts(): GradesCsvTexts = GradesCsvTexts(
    classHeader = stringResource(Res.string.data_export_csv_class),
    evaluationHeader = stringResource(Res.string.data_export_csv_evaluation),
    rubricHeader = stringResource(Res.string.data_export_csv_rubric),
    subjectHeader = stringResource(Res.string.data_export_csv_subject),
    studentHeader = stringResource(Res.string.data_export_csv_student),
    leftClassHeader = stringResource(Res.string.data_export_csv_left_class),
    statusHeader = stringResource(Res.string.data_export_csv_status),
    gradedCriteriaHeader = stringResource(Res.string.data_export_csv_graded_criteria),
    totalCriteriaHeader = stringResource(Res.string.data_export_csv_total_criteria),
    percentHeader = stringResource(Res.string.data_export_csv_percent),
    gradeHeader = stringResource(Res.string.data_export_csv_grade),
    yes = stringResource(Res.string.data_export_csv_yes),
    notStarted = stringResource(Res.string.data_export_csv_not_started),
    inProgress = stringResource(Res.string.data_export_csv_in_progress),
    complete = stringResource(Res.string.data_export_csv_complete),
    unreadable = stringResource(Res.string.data_export_csv_unreadable),
    notCalculated = stringResource(Res.string.data_export_csv_not_calculated),
)
