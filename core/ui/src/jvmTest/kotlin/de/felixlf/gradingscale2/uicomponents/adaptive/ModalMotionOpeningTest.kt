package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val WINDOW_HEIGHT = 800

/** The opening ends in one of them, and only a change in that one frame leaves the sheet beside its place. */
private const val FRAMES_OF_OPENING = 45
private const val SETTLING_MILLIS = 2_000L
private const val FRAMES_OF_KEYBOARD = 12

/** Longer than [ModalMotion.awaitRest] waits. */
private const val TOO_LONG_MILLIS = 6_000L

/** Material forgets where a sheet belongs that changes in the last frame of its opening. Nobody may wait for it for ever. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class ModalMotionOpeningTest {
    private data class Place(val contentHeight: Int = 200, val statusBar: Int = 0, val keyboard: Int = 0)

    private var place by mutableStateOf(Place())
    private var isAwaited by mutableStateOf(false)
    private var answer: Boolean? = null
    private var dismissals = 0
    private lateinit var motion: ModalMotion

    private fun runSheet(start: Place, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 400, height = WINDOW_HEIGHT) {
            motion = ModalMotion()
            place = start
            isAwaited = false
            answer = null
            dismissals = 0
            mainClock.autoAdvance = false
            setContent {
                val insets = object : PlatformWindowInsets {
                    override val ime = PlatformInsets(bottom = place.keyboard)
                    override val statusBars = PlatformInsets(top = place.statusBar)
                    override val systemBars = PlatformInsets(top = place.statusBar)
                }
                CompositionLocalProvider(LocalPlatformWindowInsets provides insets, LocalDensity provides Density(1f)) {
                    LaunchedEffect(isAwaited) { if (isAwaited) answer = motion.awaitRest() }
                    AdaptiveModal(layout = AdaptiveLayout.Phone, onDismissRequest = { dismissals++ }, motion = motion) {
                        Spacer(modifier = Modifier.fillMaxWidth().height(place.contentHeight.dp))
                    }
                }
            }
            check()
        }

    /** Idle alone is not enough: a sheet is put right a moment after its last change. */
    private fun ComposeUiTest.settle() {
        mainClock.advanceTimeBy(SETTLING_MILLIS)
        mainClock.autoAdvance = true
        waitForIdle()
    }

    private fun ComposeUiTest.sheet() = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))

    private fun placeOf(settled: Place): DpRect {
        lateinit var bounds: DpRect
        runSheet(settled) {
            settle()
            bounds = sheet().getUnclippedBoundsInRoot()
        }
        return bounds
    }

    /** Several [steps] arrive in one frame each, as from a keyboard that slides in. */
    private fun assertStandsAfterEveryFrame(start: Place, steps: List<Place>) {
        val expected = placeOf(steps.last())
        var framesSeenMoving = 0
        for (frame in 0..FRAMES_OF_OPENING) {
            runSheet(start) {
                repeat(frame) { mainClock.advanceTimeByFrame() }
                if (motion.isMoving) framesSeenMoving++
                steps.forEach { step ->
                    place = step
                    mainClock.advanceTimeByFrame()
                }
                isAwaited = true
                settle()

                val change = "$start to ${steps.last()} in frame $frame"
                assertFalse(motion.isMoving, change)
                assertEquals(true, answer, change)
                assertEquals(expected, sheet().getUnclippedBoundsInRoot(), change)
                assertEquals(0, dismissals, change)
            }
        }
        assertTrue(framesSeenMoving in 5 until FRAMES_OF_OPENING, "The end of the opening must be among the frames, was $framesSeenMoving")
    }

    @Test
    fun `A sheet whose content grows or shrinks while it opens comes to rest`() {
        listOf(420, 2_000, 120, 201).forEach { height ->
            assertStandsAfterEveryFrame(Place(), listOf(Place(contentHeight = height)))
        }
    }

    @Test
    fun `A tall sheet whose top inset changes while it opens comes to rest`() {
        val tall = Place(contentHeight = 2_000)
        assertStandsAfterEveryFrame(tall, listOf(tall.copy(statusBar = 60)))
        assertStandsAfterEveryFrame(tall.copy(statusBar = 60), listOf(tall))
    }

    @Test
    fun `A sheet comes to rest when a keyboard comes or goes at once while it opens`() {
        listOf(Place(), Place(contentHeight = 500), Place(contentHeight = 2_000)).forEach { start ->
            assertStandsAfterEveryFrame(start, listOf(start.copy(keyboard = 300)))
            assertStandsAfterEveryFrame(start.copy(keyboard = 300), listOf(start))
        }
    }

    @Test
    fun `A sheet comes to rest when a keyboard slides in while it opens`() {
        val steps = (1..FRAMES_OF_KEYBOARD).map { Place(keyboard = it * 25) }
        assertStandsAfterEveryFrame(Place(), steps)
    }

    @Test
    fun `Who waits for a sheet that a finger holds gets an answer, but not that it rests`() = runSheet(Place()) {
        settle()
        sheet().performTouchInput {
            down(topCenter + Offset(0f, 8f))
            repeat(2) { moveBy(Offset(0f, 22f)) }
        }
        mainClock.autoAdvance = false
        isAwaited = true
        mainClock.advanceTimeBy(1_000)
        assertNull(answer)

        mainClock.advanceTimeBy(TOO_LONG_MILLIS)

        assertEquals(false, answer)
        assertTrue(motion.isMoving)
    }
}
