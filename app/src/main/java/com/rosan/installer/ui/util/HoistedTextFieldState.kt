// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.util

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A [TextFieldState] for text whose source of truth lives outside the field, such as in a view model.
 *
 * User edits are reported through [onValueChange]. When [value] changes for another reason, such as
 * a clear action or loaded data, the field text is replaced. Values that echo text the user already
 * typed are ignored, so a late update cannot overwrite newer input.
 */
@Composable
fun rememberHoistedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val sync = remember { HoistedTextSync(initialText = value) }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (sync.onFieldText(text)) currentOnValueChange(text)
        }
    }
    LaunchedEffect(value) {
        sync.onOwnerValue(value, state.text.toString())?.let(state::setTextAndPlaceCursorAtEnd)
    }
    return state
}

/**
 * Decides which field edits to report and which owner values to apply.
 *
 * It remembers the edits sent to the owner until they come back, and skips reporting the text it
 * sets itself.
 */
internal class HoistedTextSync(initialText: String) {
    private val pending = ArrayDeque<String>()
    private var skipNext: String? = initialText

    /** Returns whether [text] from the field is a user edit to report. */
    fun onFieldText(text: String): Boolean {
        val skip = text == skipNext
        skipNext = null
        if (skip) return false
        pending.addLast(text)
        if (pending.size > MAX_PENDING) pending.removeFirst()
        return true
    }

    /** Returns the text to put in the field for an owner [value], or null to keep [fieldText]. */
    fun onOwnerValue(value: String, fieldText: String): String? {
        val echoIndex = pending.indexOf(value)
        if (echoIndex >= 0) {
            // The value echoes our own edit; drop it and the older edits it supersedes.
            repeat(echoIndex + 1) { pending.removeFirst() }
            return null
        }
        if (fieldText == value) return null
        pending.clear()
        skipNext = value
        return value
    }

    private companion object {
        // An owner that ignores edits never echoes them; keep the queue bounded.
        const val MAX_PENDING = 64
    }
}
