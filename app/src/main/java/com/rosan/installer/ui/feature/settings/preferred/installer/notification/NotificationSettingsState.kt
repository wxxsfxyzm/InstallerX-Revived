// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.notification

import com.rosan.installer.domain.settings.model.preferences.NotificationStyle

data class NotificationSettingsState(
    val currentStyle: NotificationStyle = NotificationStyle.STANDARD,
    val miIslandBypassRestriction: Boolean = false,
    val miIslandOuterGlow: Boolean = true,
    val successAutoClearSeconds: Int = 10,
    val showDialogOnPress: Boolean = false,
    val miIslandBlockingInterval: Int = 100,
)
