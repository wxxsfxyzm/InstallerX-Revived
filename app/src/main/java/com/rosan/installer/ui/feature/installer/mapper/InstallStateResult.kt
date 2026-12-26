// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer.mapper

import androidx.compose.ui.graphics.Color
import com.rosan.installer.ui.core.widgets.chip.NoticeModel

// Encapsulate UI resources to keep the function signature clean
data class InstallNoticeResources(
    // String
    val tagDowngrade: String,
    val textDowngrade: String,
    val tagSignature: String,
    val tagSignatureMatch: String,
    val tagSignatureRotation: String,
    val tagSignatureRotationUnconfirmed: String,
    val tagAospSignature: String,
    val textAospSignature: String,
    val textSigNewInstall: String,
    val textSigMatch: String,
    val textSigRotationCompatible: String,
    val textSigCandidateRotationUnconfirmed: String,
    val textSigMismatch: String,
    val textSigUnknown: String,
    val textSigAnalysisIssue: String,
    val textSigSigningBlockNotInstalled: String,
    val textSigSigningBlockMatch: String,
    val textSigSigningBlockUnknown: String,
    val labelPendingSignature: String,
    val labelInstalledSignature: String,
    val labelSignatureAnalysisIssues: String,
    val labelSignatureVerificationFailedFiles: String,
    val labelSignatureSplitMismatchFiles: String,
    val labelSignatureDuplicateSplitNames: String,
    val labelSignatureSchemes: String,
    val labelSignatureDeclaredSchemes: String,
    val labelSignatureCertificate: String,
    val labelSignatureCurrentCertificate: String,
    val labelSignatureCertificateLineage: String,
    val labelSignatureLineageCertificate: String,
    val labelSignatureCurrentMarker: String,
    val labelSignatureSha256: String,
    val labelSignatureSourceStampSha256: String,
    val labelSignatureSourceStamp: String,
    val labelSignatureSourceStampStatus: String,
    val textSourceStampUnverified: String,
    val textSourceStampVerified: String,
    val textSourceStampFailed: String,
    val textSourceStampCertificateMismatch: String,
    val textSourceStampVerificationError: String,
    val labelSignatureSourceStampTimestamp: String,
    val labelSignatureSourceStampCertificate: String,
    val labelSignatureSourceStampLineage: String,
    val labelSignatureInformation: String,
    val labelSignatureSha1: String,
    val labelSignatureSubject: String,
    val labelSignatureIssuer: String,
    val labelSignatureValidFrom: String,
    val labelSignatureValidUntil: String,
    val labelSignaturePublicKeyAlgorithm: String,
    val labelSignatureAlgorithm: String,
    val labelSignatureWarnings: String,
    val labelSignatureErrors: String,
    val labelSignatureNoCertificates: String,
    val tagSdk: String,
    val textSdkIncompatible: String,
    val tagOplusOsdk: String,
    val textOplusOsdkIncompatible: String,
    val tagArch32: String,
    val textArch32: String,
    val tagEmulated: String,
    val textArchMismatchFormat: String, // Expecting a string with 2 placeholders
    val tagPermissionsAdded: (Int) -> String = { "" },
    val tagPermissionsRemoved: (Int) -> String = { "" },
    val tagPermissionsChangedFormat: String = "",
    val textPermissionsAdded: String = "",
    val textPermissionsRemoved: String = "",
    val textPermissionDangerous: String = "",
    val tagIdentical: String,
    val textIdentical: String,
    // Xposed specific strings
    val tagXposed: String,
    val labelXposedMinApi: String,
    val labelXposedTargetApi: String,

    // Color
    val errorColor: Color,
    val tertiaryColor: Color,
    val primaryColor: Color,
    val labelSignatureHybridClassical: String = "",
    val labelSignatureHybridPqc: String = "",
)

// Return type containing the list and the button ID
data class InstallStateResult(
    val notices: List<NoticeModel>,
    val buttonTextId: Int,
    val isOplusOsdkIncompatible: Boolean,
)
