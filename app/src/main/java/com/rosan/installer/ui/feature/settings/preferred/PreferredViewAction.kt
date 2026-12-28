// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred

sealed interface PreferredViewAction {
    data class ChangeInternetAccess(val enabled: Boolean) : PreferredViewAction

    data class SetAdbVerifyEnabledState(val enabled: Boolean) : PreferredViewAction

    data object RequestIgnoreBatteryOptimization : PreferredViewAction

    data object RefreshIgnoreBatteryOptimizationStatus : PreferredViewAction

    data class ChangeShowLauncherIcon(val showLauncherIcon: Boolean) : PreferredViewAction

    data class SetDefaultInstaller(val lock: Boolean) : PreferredViewAction

    data object RequestExportBackup : PreferredViewAction

    data class PrepareRestoreBackup(val rawJson: String) : PreferredViewAction

    data object ConfirmRestoreBackup : PreferredViewAction
}
