// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer

import com.rosan.installer.domain.settings.model.app.NamedPackage
import com.rosan.installer.domain.settings.model.app.SharedUid
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.BiometricAuthMode

sealed interface InstallerSettingsAction {
    data class ChangeGlobalAuthorizer(val authorizer: Authorizer) : InstallerSettingsAction
    data class ChangeBiometricAuth(val mode: BiometricAuthMode) : InstallerSettingsAction
    data class ChangeShowOPPOSpecial(val show: Boolean) : InstallerSettingsAction
    data class ChangeCheckAppSignature(val check: Boolean) : InstallerSettingsAction
    data class ChangeCheckSourceStamp(val check: Boolean) : InstallerSettingsAction
    data class ChangeShowSignatureInfoOnMatch(val show: Boolean) : InstallerSettingsAction
    data class ChangeShowSignatureDetails(val show: Boolean) : InstallerSettingsAction
    data class ChangeShowArchitectureInfo(val show: Boolean) : InstallerSettingsAction
    data class ChangeScanBundleArchitectures(val scan: Boolean) : InstallerSettingsAction
    data class ChangeDetectXposedModule(val detect: Boolean) : InstallerSettingsAction
    data class ChangeQuickOpenLSPosed(val open: Boolean) : InstallerSettingsAction

    // --- Collection Management ---
    data class AddManagedInstallerPackage(val pkg: NamedPackage) : InstallerSettingsAction
    data class RemoveManagedInstallerPackage(val pkg: NamedPackage) : InstallerSettingsAction
    data class AddManagedBlacklistPackage(val pkg: NamedPackage) : InstallerSettingsAction
    data class RemoveManagedBlacklistPackage(val pkg: NamedPackage) : InstallerSettingsAction
    data class AddManagedSharedUserIdBlacklist(val uid: SharedUid) : InstallerSettingsAction
    data class RemoveManagedSharedUserIdBlacklist(val uid: SharedUid) : InstallerSettingsAction
    data class AddManagedSharedUserIdExemptedPackages(val pkg: NamedPackage) : InstallerSettingsAction
    data class RemoveManagedSharedUserIdExemptedPackages(val pkg: NamedPackage) : InstallerSettingsAction

    data class MoveManagedInstallerPackage(val fromIndex: Int, val toIndex: Int) : InstallerSettingsAction
    data class MoveManagedBlacklistPackage(val fromIndex: Int, val toIndex: Int) : InstallerSettingsAction
    data class MoveManagedSharedUserIdBlacklist(val fromIndex: Int, val toIndex: Int) : InstallerSettingsAction
    data class MoveManagedSharedUserIdExemptedPackages(val fromIndex: Int, val toIndex: Int) : InstallerSettingsAction
}
