// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.config.apply

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap

/**
 * The icon of [app] for one list row.
 *
 * Each row loads its own icon, so a finished load recomposes only that row. A row that scrolls back
 * into view starts with the already loaded icon.
 */
@Composable
fun rememberApplyAppIcon(viewModel: ApplyViewModel, app: ApplyViewApp): State<ImageBitmap?> = produceState(viewModel.peekIcon(app), viewModel, app.packageName, app.lastUpdateTime) {
    value = viewModel.loadIcon(app)
}
