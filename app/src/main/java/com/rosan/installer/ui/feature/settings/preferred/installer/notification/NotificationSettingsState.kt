// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.notification

import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle

data class NotificationSettingsState(
    val currentStyle: NotificationStyle = NotificationStyle.STANDARD,
    val supportsLiveActivity: Boolean = false,
    val supportsMiIsland: Boolean = false,
    val supportsVivoIsland: Boolean = false,
    val vivoIslandBypassRestriction: Boolean = false,
    val isSystemApp: Boolean = false,
    val authorizer: Authorizer = Authorizer.None,
    val miIslandBypassRestriction: Boolean = false,
    val miIslandOuterGlow: Boolean = true,
    val successAutoClearSeconds: Int = 10,
    val showDialogOnPress: Boolean = false,
    val miIslandBlockingInterval: Int = 100,
) {
    // Dynamically build dropdown options based on device capabilities
    val styleOptions = buildList {
        add(NotificationStyle.STANDARD)
        if (supportsLiveActivity) add(NotificationStyle.LIVE_ACTIVITY)
        if (supportsMiIsland) add(NotificationStyle.MI_ISLAND)
        if (supportsVivoIsland) add(NotificationStyle.VIVO_ISLAND)
    }
    val selectedIndex = styleOptions.indexOf(currentStyle).coerceAtLeast(0)
    val selectedStyle = styleOptions[selectedIndex]
}
