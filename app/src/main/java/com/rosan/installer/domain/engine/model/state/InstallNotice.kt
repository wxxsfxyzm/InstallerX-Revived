// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.model.state

import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.domain.engine.model.packageinfo.AppSignatureInfo
import com.rosan.installer.domain.engine.model.packageinfo.PackageSignatureAnalysis
import com.rosan.installer.domain.engine.model.packageinfo.SignatureMatchStatus
import com.rosan.installer.domain.engine.model.packageinfo.SigningBlockCertificateStatus

data class SignatureNoticeDetails(
    val pendingSignatureInfo: AppSignatureInfo?,
    val installedSignatureInfo: AppSignatureInfo?,
    val packageSignatureAnalysis: PackageSignatureAnalysis = PackageSignatureAnalysis(),
)

/**
 * Represents specific notices (warnings or informational messages)
 * generated during package analysis.
 */
sealed interface InstallNotice {
    // --- Warnings (Usually displayed with error/tertiary colors) ---
    data object Downgrade : InstallNotice
    data class SignatureSummary(
        val status: SignatureMatchStatus,
        val details: SignatureNoticeDetails? = null,
        val hasPackageSignatureIssues: Boolean = false,
    ) : InstallNotice

    data class SignatureMismatch(val details: SignatureNoticeDetails? = null, val hasPackageSignatureIssues: Boolean = false) : InstallNotice

    data class SignatureUnknown(val details: SignatureNoticeDetails? = null, val hasPackageSignatureIssues: Boolean = false) : InstallNotice
    data class SigningBlockOnly(
        val certificateStatus: SigningBlockCertificateStatus,
        val details: SignatureNoticeDetails? = null,
    ) : InstallNotice
    data object SdkIncompatible : InstallNotice
    data class OplusOsdkIncompatible(val required: String, val device: String) : InstallNotice
    data object Arch32On64 : InstallNotice

    /**
     * Native architectures contained in the selected files. An empty set means the
     * package has no native libraries. [installedArch] is the ABI the installed
     * app currently runs with, when known.
     */
    data class ArchitectureInfo(
        val architectures: Set<Architecture>,
        val installedArch: Architecture? = null,
        // True when a selected split's native libraries could not be read, so a
        // missing installed ABI is not yet evidence of an architecture change
        val nativeLibrariesUnknown: Boolean = false,
    ) : InstallNotice
    data class Emulated(val appArch: Architecture, val sysArch: Architecture) : InstallNotice

    /**
     * Permissions this package adds or removes compared with the installed app.
     * [addedDangerous] is the subset of [added] with dangerous protection level.
     */
    data class PermissionChanges(
        val added: List<String>,
        val removed: List<String>,
        val addedDangerous: List<String> = emptyList(),
    ) : InstallNotice

    // --- Info (Usually displayed with primary/neutral colors) ---
    data class AospSignature(val keyNames: Set<String>) : InstallNotice
    data object Identical : InstallNotice
    data class Xposed(val minApi: String?, val targetApi: String?, val description: String?) : InstallNotice
}
