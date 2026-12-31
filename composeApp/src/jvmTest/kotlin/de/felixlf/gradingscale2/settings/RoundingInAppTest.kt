package de.felixlf.gradingscale2.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import de.felixlf.gradingscale2.coachmark.CoachMarkTestWorld
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.features.export.ExamTableDataBuilder
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableHtmlFormatter
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableTsvFormatter
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.PathSteps
import de.felixlf.gradingscale2.navigation.walk
import kotlinx.collections.immutable.persistentListOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The chosen decimals (#398), from the settings window to every number beside a grade in the calculators and Grades List,
 * on the screen that is open. What was typed and the thresholds stay. Rubrics and classes: [RoundingOfResultsInAppTest].
 */
@OptIn(ExperimentalTestApi::class)
class RoundingInAppTest {
    private val scale = GradeScale(
        id = "scale",
        gradeScaleName = "Scale",
        totalPoints = 27.5,
        grades = persistentListOf(grade("1", 0.92), grade("2", 0.815), grade("3", 0.0)),
    )
    private val savedTables = mutableListOf<String>()

    /** The real ones, which know nothing of the rest of their module. */
    private val useCases = koinApplication { modules(usecasesModule) }.koin
    private val examTable = module {
        single<ExamTableDataBuilder> { useCases.get() }
        single<GradeScaleTableHtmlFormatter> { useCases.get() }
        single<GradeScaleTableTsvFormatter> { useCases.get() }
        single<WorkbookWriter> {
            object : WorkbookWriter {
                override fun write(table: SheetTable, name: String) =
                    ExportFile(name, "text", table.rows.joinToString("|") { row -> row[1].text }.encodeToByteArray())
            }
        }
        single<ExportFileSaver> {
            object : ExportFileSaver {
                override suspend fun save(file: ExportFile): ExportSaveResult {
                    savedTables += file.content.decodeToString()
                    return ExportSaveResult.Saved(SavedPlace.Chosen)
                }
            }
        }
        single<TableClipboardExporter> {
            object : TableClipboardExporter {
                override suspend fun copyTableToClipboard(html: String, plainText: String) = true
            }
        }
    }
    private val app = NavTestApp(
        CoachMarkTestWorld(
            seenAtStart = CoachMarkScreen.entries.toSet(),
            scales = persistentListOf(scale),
            lastSelectedId = scale.id,
            weightedGrades = persistentListOf(WeightedGrade(percentage = 0.8567, weight = 1.5, uuid = "w")),
        ).modules + settingsFeatureModule + examTable,
    )

    private fun grade(name: String, percentage: Double) =
        Grade(namedGrade = name, percentage = percentage, idOfGradeScale = "scale", nameOfScale = "Scale", uuid = name)

    private fun PathSteps.field(label: String) = test.onNode(hasSetTextAction() and hasText(label))

    private fun PathSteps.type(label: String, text: String) {
        field(label).requestFocus()
        field(label).performTextReplacement(text)
        settle()
    }

    private fun PathSteps.assertCalculator(percentage: String, points: String) {
        field("Percentage").assertTextContains(percentage)
        field("Points").assertTextContains(points)
        field("Total points").assertTextContains("30.5")
        assertTexts(listOf("$points / 30.5 Points"))
    }

    @Test
    fun `The calculator follows, and with two decimals again it shows the old numbers`() = app.walk(WIDE) {
        go { selectTab(Destinations.GradeScaleCalculator) }
        type("Total points", "30.5")
        type("Percentage", "72.38")
        assertCalculator(percentage = "72.38", points = "22.08")

        chooseDecimals("Whole")
        assertCalculator(percentage = "72", points = "22")
        chooseDecimals("1 decimal")
        assertCalculator(percentage = "72.4", points = "22.1")
        chooseDecimals("2 decimals")
        assertCalculator(percentage = "72.38", points = "22.08")
    }

    @Test
    fun `The option is still chosen after the process ended`() = app.walk(WIDE) {
        go { selectTab(Destinations.GradeScaleList) }
        assertTexts(listOf("8.15 pts"))
        chooseDecimals("Whole")

        with(app) { test.endProcessAndReopen() }

        assertTexts(shown = listOf("9 pts"), notShown = listOf("8.15 pts"))
        tapText("Settings")
        test.onNodeWithText("Whole").assertIsSelected()
    }

    /** 85.67 % of 1.5 points is 1.29, the grade a 2 (from 81.5 %). The weight is typed and stays. */
    @Test
    fun `The weighted calculator follows, on its cards, in the result and in the dialog`() = app.walk(WIDE) {
        go { selectTab(Destinations.WeightedGradeCalculator) }
        assertTexts(listOf("85.67\u00A0%\u00A0• 1.29\u00A0pts", "1.29 / 1.5 pts"))

        chooseDecimals("1 decimal")

        assertTexts(shown = listOf("85.7\u00A0%\u00A0• 1.3\u00A0pts", "1.3 / 1.5 pts"), notShown = listOf("85.67", "1.29"))
        tap(test.onNode(hasText("85.7\u00A0%\u00A0• 1.3\u00A0pts", substring = true) and hasClickAction()))
        settle()
        field("Percentage").assertTextContains("85.7")
        field("Score").assertTextContains("1.3")
        field("Weight").assertTextContains("1.5")
        assertTexts(listOf("2: 81.5–91.9%"))
    }

    /** 81.5 % of 27.5 points are 22.4125: fewer would not be enough, so the text is raised. */
    @Test
    fun `Grades List shows the needed points with the option and its thresholds as typed`() = app.walk(WIDE) {
        go { selectTab(Destinations.GradeScaleList) }
        type("Total Points", "27.5")
        assertTexts(listOf("25.3 pts", "22.42 pts", "81.5"))

        chooseDecimals("Whole")

        assertTexts(shown = listOf("26 pts", "23 pts", "81.5"), notShown = listOf("25.3 pts", "22.42 pts"))
    }

    @Test
    fun `The exam table and its file have the points of the list`() = app.walk(WIDE) {
        go { selectTab(Destinations.GradeScaleList) }
        chooseDecimals("Whole")

        type("Total Points", "27.5")
        tapNamed("Export Exam Table")
        settle()
        assertTexts(shown = listOf("≥ 26", "≥ 23", "≥ 81.5%", "27.5"), notShown = listOf("25.3", "22.42"))
        tapText("Save Excel file (.xlsx)")
        settle()

        assertEquals(listOf("≥ 26|≥ 23|≥ 0"), savedTables)
    }

    private companion object {
        const val WIDE = 1300
    }
}
