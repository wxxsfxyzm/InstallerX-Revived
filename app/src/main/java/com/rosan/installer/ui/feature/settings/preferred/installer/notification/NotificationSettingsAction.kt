// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.notification

import com.rosan.installer.domain.settings.model.preferences.NotificationStyle

sealed interface NotificationSettingsAction {
    data class ChangeVivoIslandBypassRestriction(val enabled: Boolean) : NotificationSettingsAction

    data class ChangeStyle(val style: NotificationStyle) : NotificationSettingsAction

    data class ChangeAutoClearSeconds(val seconds: Int) : NotificationSettingsAction

    data class ChangeShowDialogOnPress(val show: Boolean) : NotificationSettingsAction

    data class ChangeMiIslandBypassRestriction(val bypass: Boolean) : NotificationSettingsAction

    data class ChangeMiIslandOuterGlow(val glow: Boolean) : NotificationSettingsAction

    data class ChangeMiIslandBlockingInterval(val ms: Int) : NotificationSettingsAction
}
