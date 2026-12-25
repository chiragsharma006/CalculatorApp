package com.calculator.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.platform.SoftwareKeyboardController
import kotlinx.coroutines.awaitCancellation

/**
 * Wraps [content] and blocks Android's software keyboard (IME) across all Compose text-input
 * layers ([LocalTextInputService], [LocalSoftwareKeyboardController], and [InterceptPlatformTextInput])
 * while preserving native BasicTextField cursor, handle dragging, OS loupe magnifier, and text selection.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Suppress("DEPRECATION")
@Composable
fun NoSoftKeyboard(
    content: @Composable () -> Unit
) {
    val rootKeyboardController = LocalSoftwareKeyboardController.current
    val blockedKeyboardController = remember(rootKeyboardController) {
        object : SoftwareKeyboardController {
            override fun show() {
                // Intentionally suppress soft keyboard for custom-keypad numeric fields
            }

            override fun hide() {
                rootKeyboardController?.hide()
            }
        }
    }

    CompositionLocalProvider(
        LocalTextInputService provides null,
        LocalSoftwareKeyboardController provides blockedKeyboardController
    ) {
        InterceptPlatformTextInput(
            interceptor = { _, _ -> awaitCancellation() },
            content = content
        )
    }
}
