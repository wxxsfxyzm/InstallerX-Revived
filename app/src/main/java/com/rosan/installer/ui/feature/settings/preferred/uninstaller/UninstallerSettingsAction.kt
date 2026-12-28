// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.uninstaller

import com.rosan.installer.domain.settings.model.config.Authorizer

sealed interface UninstallerSettingsAction {
    data class ChangeAuthorizer(val authorizer: Authorizer, val command: String = "") : UninstallerSettingsAction

    data class ToggleGlobalUninstallFlag(val flag: Int, val enable: Boolean) : UninstallerSettingsAction

    data class ChangeBiometricAuth(val require: Boolean) : UninstallerSettingsAction
}
