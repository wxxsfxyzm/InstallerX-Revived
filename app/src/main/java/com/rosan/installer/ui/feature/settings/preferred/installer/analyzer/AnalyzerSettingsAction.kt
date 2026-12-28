// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.analyzer

sealed interface AnalyzerSettingsAction {
    data class ChangeCheckAppSignature(val check: Boolean) : AnalyzerSettingsAction

    data class ChangeCheckSourceStamp(val check: Boolean) : AnalyzerSettingsAction

    data class ChangeShowSignatureInfoOnMatch(val show: Boolean) : AnalyzerSettingsAction

    data class ChangeShowSignatureDetails(val show: Boolean) : AnalyzerSettingsAction

    data class ChangeShowArchitectureInfo(val show: Boolean) : AnalyzerSettingsAction

    data class ChangeScanBundleArchitectures(val scan: Boolean) : AnalyzerSettingsAction

    data class ChangeDetectXposedModule(val detect: Boolean) : AnalyzerSettingsAction

    data class ChangeQuickOpenLSPosed(val open: Boolean) : AnalyzerSettingsAction
}
