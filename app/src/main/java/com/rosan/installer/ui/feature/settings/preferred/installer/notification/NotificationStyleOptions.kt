// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.notification

import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.config.supportsVivoIslandScene
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle

internal val NotificationSettingsState.showVivoIslandBypass: Boolean
    get() = selectedStyle == NotificationStyle.VIVO_ISLAND

private val NotificationSettingsState.canRegisterVivoIslandScene: Boolean
    get() = isSystemApp || authorizer.supportsVivoIslandScene

internal val NotificationSettingsState.vivoIslandBypassEnabled: Boolean
    get() = canRegisterVivoIslandScene || vivoIslandBypassRestriction

internal val NotificationSettingsState.vivoIslandBypassSummary: Int
    get() = if (canRegisterVivoIslandScene) {
        R.string.lab_vivo_island_bypass_restriction_desc
    } else {
        R.string.lab_vivo_island_requires_authorizer
    }

internal val NotificationStyle.labelRes: Int
    get() = when (this) {
        NotificationStyle.STANDARD -> R.string.notification_style_standard
        NotificationStyle.LIVE_ACTIVITY -> R.string.notification_style_live_activity
        NotificationStyle.MI_ISLAND -> R.string.notification_style_mi_island
        NotificationStyle.VIVO_ISLAND -> R.string.notification_style_vivo_island
    }
