package com.example.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Tracks root-window bounds of active text input fields inside a screen or dialog so tapping
 * anywhere outside an input field hides the keyboard without blocking taps on buttons, switches,
 * or transferring focus cleanly to another input field.
 */
@Stable
class KeyboardInputBoundsRegistry {
    private val boundsByKey = mutableMapOf<Any, Rect>()

    fun update(key: Any, boundsInRoot: Rect) {
        boundsByKey[key] = boundsInRoot
    }

    fun remove(key: Any) {
        boundsByKey.remove(key)
    }

    fun contains(positionInRoot: Offset): Boolean {
        return boundsByKey.values.any { it.contains(positionInRoot) }
    }
}

@Composable
fun rememberKeyboardInputBoundsRegistry(): KeyboardInputBoundsRegistry {
    return remember { KeyboardInputBoundsRegistry() }
}

/**
 * Registers a text input's root-window bounds with [registry] while composed.
 */
fun Modifier.trackKeyboardInputBounds(
    registry: KeyboardInputBoundsRegistry,
    key: Any
): Modifier = composed {
    DisposableEffect(registry, key) {
        onDispose { registry.remove(key) }
    }
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            registry.update(key, coords.boundsInRoot())
        }
    }
}

/**
 * Dismisses focus and hides the software keyboard when the user taps anywhere inside this
 * container that does not fall within a text input tracked by [registry].
 * Pointer events are observed in [PointerEventPass.Initial] and never consumed, so child
 * buttons, switches, cards, scroll containers, and other text fields continue to work normally.
 */
fun Modifier.dismissKeyboardOnTapOutsideInputs(
    registry: KeyboardInputBoundsRegistry,
    onBeforeDismiss: (() -> Unit)? = null
): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val currentOnBeforeDismiss by rememberUpdatedState(onBeforeDismiss)
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    this
        .onGloballyPositioned { coords ->
            containerCoords = coords
        }
        .pointerInput(registry) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var isTap = true
                var upPosition = down.position
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > touchSlop) {
                        isTap = false
                    }
                    if (!change.pressed) {
                        upPosition = change.position
                        break
                    }
                }
                if (isTap) {
                    val coords = containerCoords
                    val rootPos = if (coords != null && coords.isAttached) {
                        coords.localToRoot(upPosition)
                    } else {
                        upPosition
                    }
                    if (!registry.contains(rootPos)) {
                        currentOnBeforeDismiss?.invoke()
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    }
                }
            }
        }
}

/**
 * Intercepts hardware/soft Enter and NumPad Enter keys and executes [onEnter] so form fields
 * consistently advance to the next field or hide the keyboard on the last field.
 */
fun Modifier.handleEnterKey(onEnter: () -> Unit): Modifier = onPreviewKeyEvent { keyEvent ->
    if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
        if (keyEvent.type == KeyEventType.KeyDown) {
            onEnter()
        }
        true
    } else {
        false
    }
}

/**
 * Safely requests focus without throwing if the target field has not been attached yet.
 */
fun FocusRequester.safeRequestFocus(fallback: () -> Unit = {}) {
    try {
        requestFocus()
    } catch (_: IllegalStateException) {
        fallback()
    }
}
