// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.core.widgets.chip

import androidx.compose.ui.graphics.Color

// Data model to hold both short tag and full description
data class NoticeModel(
    val shortLabel: String, // Displayed on the chip
    val fullDescription: String, // Displayed in the dialog
    val color: Color, // Color of the chip
)

/**
 * Looks up the live notice for an open chip dialog. Matching by [NoticeModel.shortLabel]
 * keeps the dialog in sync when later recomposition updates the description, and
 * returns null when that chip is no longer present so the dialog can close.
 */
fun List<NoticeModel>.resolveLiveNotice(selected: NoticeModel?): NoticeModel? {
    if (selected == null) return null
    return firstOrNull { it.shortLabel == selected.shortLabel }
}
