package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * How much of its fixed parts a phone screen or sheet may still show. In a window lower than 480 dp (a phone on its
 * side) the keyboard leaves room for hardly more than the field, so buttons, progress and title give way to it.
 */
enum class KeyboardRoom {
    /** No keyboard, or a window of at least 480 dp: everything is shown, as designed. */
    Full,

    /** Only the title in one line, with its button. */
    Short,

    /** Not even the title fits above the field and its label. */
    FieldOnly,
    ;

    /**
     * Starts from the room before: a keyboard whose suggestion strip comes and goes must not make the title jump, so
     * [FieldOnly] ends only with the keyboard or with the low window. Called twice with the same values it gives the same
     * result. [topInset] is the status bar; at least the 24 dp that every sheet keeps are counted.
     */
    internal fun next(windowHeight: Dp, topInset: Dp, keyboard: Dp, fontScale: Float): KeyboardRoom {
        val roomBelowTitle = windowHeight - maxOf(topInset, AppSheetDefaults.MinTopInset) - keyboard - TITLE_HEIGHT
        return when {
            keyboard <= SUGGESTION_STRIP_MAX_HEIGHT || windowHeight >= LOW_WINDOW_HEIGHT -> Full
            this == FieldOnly || roomBelowTitle < FIELD_FIXED_HEIGHT + FIELD_TEXT_HEIGHT * fontScale -> FieldOnly
            else -> Short
        }
    }

    private companion object {
        /** The same limit as in [AdaptiveLayout] and the navigation. */
        val LOW_WINDOW_HEIGHT: Dp = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND.dp

        /** With a hardware keyboard Android shows only this strip, and then there is room for everything. */
        val SUGGESTION_STRIP_MAX_HEIGHT = 64.dp
        val TITLE_HEIGHT = 48.dp

        /** Of a labelled field: 32 dp of padding and 16 dp of slack. */
        val FIELD_FIXED_HEIGHT = 48.dp

        /** Of a labelled field at 100 %: 24 sp of text and 16 sp of label. */
        val FIELD_TEXT_HEIGHT = 40.dp
    }
}

/**
 * The keyboard as the window behind a sheet knows it: iOS, web and desktop tell a dialog nothing about the keyboard, so
 * [AppModalBottomSheet] passes this on. No keyboard outside a sheet.
 */
internal val LocalKeyboardOfWindow: ProvidableCompositionLocal<WindowInsets> = compositionLocalOf { WindowInsets(0) }

/** Changes only at a limit, not on every frame of the keyboard. */
@Composable
fun currentKeyboardRoom(): KeyboardRoom {
    val keyboard by rememberUpdatedState(WindowInsets.ime)
    val keyboardOfWindow by rememberUpdatedState(LocalKeyboardOfWindow.current)
    val statusBars by rememberUpdatedState(WindowInsets.statusBars)
    val density by rememberUpdatedState(LocalDensity.current)
    val windowHeight by rememberUpdatedState(currentWindowHeight())
    val room by remember {
        // Not a state: the calculation would then depend on its own result.
        var roomBefore = KeyboardRoom.Full
        derivedStateOf {
            with(density) {
                roomBefore.next(
                    windowHeight = windowHeight,
                    topInset = statusBars.getTop(this).toDp(),
                    keyboard = maxOf(keyboard.getBottom(this), keyboardOfWindow.getBottom(this)).toDp(),
                    fontScale = fontScale,
                )
            }.also { roomBefore = it }
        }
    }
    return room
}
