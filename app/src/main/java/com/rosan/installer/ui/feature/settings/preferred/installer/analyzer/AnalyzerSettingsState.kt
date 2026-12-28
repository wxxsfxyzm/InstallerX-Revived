// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.preferred.installer.analyzer

data class AnalyzerSettingsState(
    val checkAppSignature: Boolean = true,
    val checkSourceStamp: Boolean = true,
    val showSignatureInfoOnMatch: Boolean = false,
    val showSignatureDetails: Boolean = false,
    val showArchitectureInfo: Boolean = true,
    val scanBundleArchitectures: Boolean = true,
    val detectXposedModule: Boolean = true,
    val quickOpenLSPosed: Boolean = true,
)
