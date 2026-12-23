package com.example.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Keeps the IME closed while a TV remote merely moves focus over an input.
 * Pressing OK/Enter explicitly opens it. Touch input keeps the normal phone
 * behavior and opens the keyboard when the user taps the field.
 */
@Composable
fun Modifier.dpadKeyboardOnOk(): Modifier {
    val keyboard = LocalSoftwareKeyboardController.current
    val inputModeManager = LocalInputModeManager.current
    var isFocused by remember { mutableStateOf(false) }

    return this
        .onFocusChanged { state ->
            isFocused = state.isFocused
            if (state.isFocused && inputModeManager.inputMode == InputMode.Keyboard) {
                keyboard?.hide()
            }
        }
        .onPreviewKeyEvent { event ->
            val isConfirm = event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.NumPadEnter
            if (isFocused && isConfirm && event.type == KeyEventType.KeyDown) {
                keyboard?.show()
                false
            } else {
                false
            }
        }
}
