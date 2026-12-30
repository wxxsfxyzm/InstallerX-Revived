// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog

import androidx.compose.runtime.staticCompositionLocalOf
import com.rosan.installer.ui.feature.installer.InstallerViewAction

/**
 * Plays the exit animation of the installer dialog, then dispatches the action that ends it.
 *
 * Dispatch directly instead when another screen was just opened: the animation pauses once this
 * activity stops, and the action would never run.
 */
internal val LocalDialogDismiss = staticCompositionLocalOf<(InstallerViewAction) -> Unit> {
    error("No installer dialog to dismiss")
}
