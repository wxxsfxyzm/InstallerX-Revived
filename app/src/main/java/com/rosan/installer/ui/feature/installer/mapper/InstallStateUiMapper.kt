// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer.mapper

import com.rosan.installer.R
import com.rosan.installer.domain.engine.model.packageinfo.AppSignatureInfo
import com.rosan.installer.domain.engine.model.packageinfo.PackageSignatureAnalysis
import com.rosan.installer.domain.engine.model.packageinfo.SignatureCertificateInfo
import com.rosan.installer.domain.engine.model.packageinfo.SignatureMatchStatus
import com.rosan.installer.domain.engine.model.packageinfo.SigningBlockCertificateStatus
import com.rosan.installer.domain.engine.model.packageinfo.SourceStampInfo
import com.rosan.installer.domain.engine.model.packageinfo.SourceStampVerificationStatus
import com.rosan.installer.domain.engine.model.state.DomainInstallState
import com.rosan.installer.domain.engine.model.state.InstallActionType
import com.rosan.installer.domain.engine.model.state.InstallNotice
import com.rosan.installer.domain.engine.model.state.SignatureNoticeDetails
import com.rosan.installer.ui.core.widgets.chip.NoticeModel
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class InstallStateUiMapper(private val resources: InstallNoticeResources) {
    fun mapToUiState(domainState: DomainInstallState): InstallStateResult {
        val noticesUiModels = domainState.notices.map { notice ->
            mapNotice(notice)
        }

        val buttonTextId = when (domainState.actionType) {
            InstallActionType.UPGRADE -> R.string.upgrade

            InstallActionType.DOWNGRADE_INSTALL_ANYWAY,
            InstallActionType.SIGNATURE_MISMATCH_INSTALL_ANYWAY,
            -> R.string.install_anyway

            InstallActionType.UNARCHIVE -> R.string.unarchive

            InstallActionType.REINSTALL -> R.string.reinstall

            InstallActionType.INSTALL -> R.string.install
        }

        return InstallStateResult(
            notices = noticesUiModels.toMutableList(),
            buttonTextId = buttonTextId,
            isOplusOsdkIncompatible = domainState.isOplusOsdkIncompatible,
        )
    }

    private fun permissionChangeLabel(added: Int, removed: Int): String = when {
        added == 1 && removed == 1 -> resources.tagPermissionChangedFormat.format(added, removed)
        added == 1 && removed > 1 -> resources.tagPermissionChangedManyRemovedFormat.format(added, removed)
        added > 1 && removed == 1 -> resources.tagPermissionsChangedOneRemovedFormat.format(added, removed)
        added > 0 && removed > 0 -> resources.tagPermissionsChangedFormat.format(added, removed)
        added == 1 -> resources.tagPermissionAddedFormat.format(added)
        added > 0 -> resources.tagPermissionsAddedFormat.format(added)
        removed == 1 -> resources.tagPermissionRemovedFormat.format(removed)
        else -> resources.tagPermissionsRemovedFormat.format(removed)
    }

    private fun mapNotice(notice: InstallNotice) = when (notice) {
        is InstallNotice.Downgrade -> NoticeModel(
            shortLabel = resources.tagDowngrade,
            fullDescription = resources.textDowngrade,
            color = resources.errorColor,
        )

        is InstallNotice.SignatureSummary -> NoticeModel(
            shortLabel = if (notice.hasPackageSignatureIssues) {
                resources.tagSignature
            } else {
                notice.status.toSignatureChipLabel()
            },
            fullDescription = buildSignatureDescription(
                summary = if (notice.hasPackageSignatureIssues) {
                    resources.textSigAnalysisIssue
                } else {
                    notice.status.toSignatureSummaryText()
                },
                details = notice.details,
            ),
            color = if (notice.hasPackageSignatureIssues) {
                resources.errorColor
            } else {
                notice.status.toSignatureColor()
            },
        )

        is InstallNotice.SignatureMismatch -> NoticeModel(
            shortLabel = resources.tagSignature,
            fullDescription = buildSignatureDescription(
                summary = resources.textSigMismatch,
                details = notice.details,
            ),
            color = resources.errorColor,
        )

        is InstallNotice.SignatureUnknown -> NoticeModel(
            shortLabel = resources.tagSignature,
            fullDescription = buildSignatureDescription(
                summary = resources.textSigUnknown,
                details = notice.details,
            ),
            color = resources.tertiaryColor,
        )

        is InstallNotice.SigningBlockOnly -> NoticeModel(
            shortLabel = resources.tagSignature,
            fullDescription = buildSignatureDescription(
                summary = notice.certificateStatus.toSigningBlockSummaryText(),
                details = notice.details,
            ),
            color = when (notice.certificateStatus) {
                SigningBlockCertificateStatus.MATCH,
                SigningBlockCertificateStatus.NOT_INSTALLED,
                -> resources.primaryColor

                SigningBlockCertificateStatus.UNKNOWN -> resources.tertiaryColor
            },
        )

        is InstallNotice.AospSignature -> NoticeModel(
            shortLabel = resources.tagAospSignature,
            fullDescription = resources.textAospSignature.format(notice.keyNames.sorted().joinToString(", ")),
            color = resources.tertiaryColor,
        )

        is InstallNotice.SdkIncompatible -> NoticeModel(
            shortLabel = resources.tagSdk,
            fullDescription = resources.textSdkIncompatible,
            color = resources.errorColor,
        )

        is InstallNotice.OplusOsdkIncompatible -> NoticeModel(
            shortLabel = resources.tagOplusOsdk,
            fullDescription = resources.textOplusOsdkIncompatible.format(notice.device, notice.required),
            color = resources.errorColor,
        )

        is InstallNotice.Arch32On64 -> NoticeModel(
            shortLabel = resources.tagArch32,
            fullDescription = resources.textArch32,
            color = resources.tertiaryColor,
        )

        is InstallNotice.Emulated -> NoticeModel(
            shortLabel = resources.tagEmulated,
            fullDescription = resources.textArchMismatchFormat.format(notice.appArch.name, notice.sysArch.name),
            color = resources.tertiaryColor,
        )

        is InstallNotice.ArchitectureInfo -> {
            val architectures = notice.architectures.sortedBy { it.arch }
            val installedArch = notice.installedArch
            // An empty set here means a known native-free package, which also
            // drops the ABI the installed app currently runs with
            val architectureChanged = installedArch != null &&
                installedArch !in notice.architectures
            NoticeModel(
                shortLabel = when {
                    architectures.isEmpty() -> resources.tagArchNone
                    architectures.size > 1 -> resources.tagArchUniversal
                    else -> architectures.single().arch
                },
                fullDescription = buildString {
                    if (architectures.isEmpty()) {
                        append(resources.textArchNone)
                    } else {
                        append(
                            resources.textArchInfoFormat.format(
                                architectures.joinToString(", ") { it.arch },
                            ),
                        )
                    }
                    if (architectureChanged) {
                        append("\n\n")
                        append(resources.textArchChangedFormat.format(installedArch.arch))
                    }
                },
                color = if (architectureChanged) resources.tertiaryColor else resources.primaryColor,
            )
        }

        is InstallNotice.PermissionChanges -> NoticeModel(
            shortLabel = permissionChangeLabel(notice.added.size, notice.removed.size),
            fullDescription = buildString {
                if (notice.added.isNotEmpty()) {
                    append(resources.textPermissionsAdded)
                    notice.added.forEach { permission ->
                        append("\n- ")
                        append(permission)
                        if (permission in notice.addedDangerous) {
                            append(" (")
                            append(resources.textPermissionDangerous)
                            append(")")
                        }
                    }
                }
                if (notice.removed.isNotEmpty()) {
                    if (isNotEmpty()) append("\n\n")
                    append(resources.textPermissionsRemoved)
                    notice.removed.forEach { permission ->
                        append("\n- ")
                        append(permission)
                    }
                }
            },
            color = if (notice.added.isNotEmpty()) resources.tertiaryColor else resources.primaryColor,
        )

        is InstallNotice.Identical -> NoticeModel(
            shortLabel = resources.tagIdentical,
            fullDescription = resources.textIdentical,
            color = resources.primaryColor,
        )

        is InstallNotice.Xposed -> {
            val details = buildString {
                notice.minApi?.let { append("${resources.labelXposedMinApi}$it\n") }
                notice.targetApi?.let { append("${resources.labelXposedTargetApi}$it\n") }
                if (!notice.description.isNullOrBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(notice.description)
                }
            }.trim()

            NoticeModel(
                shortLabel = resources.tagXposed,
                fullDescription = details.ifEmpty { resources.tagXposed },
                color = resources.primaryColor,
            )
        }
    }

    private fun SignatureMatchStatus.toSignatureSummaryText() = when (this) {
        SignatureMatchStatus.NOT_INSTALLED -> resources.textSigNewInstall
        SignatureMatchStatus.MATCH -> resources.textSigMatch
        SignatureMatchStatus.ROTATION_COMPATIBLE -> resources.textSigRotationCompatible
        SignatureMatchStatus.CANDIDATE_ROTATION_UNCONFIRMED -> resources.textSigCandidateRotationUnconfirmed
        SignatureMatchStatus.MISMATCH -> resources.textSigMismatch
        SignatureMatchStatus.UNKNOWN_ERROR -> resources.textSigUnknown
    }

    private fun SignatureMatchStatus.toSignatureChipLabel() = when (this) {
        SignatureMatchStatus.MATCH -> resources.tagSignatureMatch
        SignatureMatchStatus.ROTATION_COMPATIBLE -> resources.tagSignatureRotation
        SignatureMatchStatus.CANDIDATE_ROTATION_UNCONFIRMED -> resources.tagSignatureRotationUnconfirmed
        else -> resources.tagSignature
    }

    private fun SignatureMatchStatus.toSignatureColor() = when (this) {
        SignatureMatchStatus.MISMATCH -> resources.errorColor

        SignatureMatchStatus.ROTATION_COMPATIBLE,
        SignatureMatchStatus.CANDIDATE_ROTATION_UNCONFIRMED,
        SignatureMatchStatus.UNKNOWN_ERROR,
        -> resources.tertiaryColor

        SignatureMatchStatus.NOT_INSTALLED,
        SignatureMatchStatus.MATCH,
        -> resources.primaryColor
    }

    private fun SigningBlockCertificateStatus.toSigningBlockSummaryText() = when (this) {
        SigningBlockCertificateStatus.NOT_INSTALLED -> resources.textSigSigningBlockNotInstalled
        SigningBlockCertificateStatus.MATCH -> resources.textSigSigningBlockMatch
        SigningBlockCertificateStatus.UNKNOWN -> resources.textSigSigningBlockUnknown
    }

    private fun buildSignatureDescription(summary: String, details: SignatureNoticeDetails?): String {
        val detailText = details?.toDisplayText().orEmpty()
        return if (detailText.isBlank()) summary else "$summary\n\n$detailText"
    }

    private fun SignatureNoticeDetails.toDisplayText(): String = buildString {
        pendingSignatureInfo?.let { info ->
            appendSignatureInfo(resources.labelPendingSignature, info)
        }
        installedSignatureInfo?.let { info ->
            if (isNotEmpty()) append("\n\n")
            appendSignatureInfo(resources.labelInstalledSignature, info)
        }
        if (packageSignatureAnalysis.hasIssues) {
            if (isNotEmpty()) append("\n\n")
            appendPackageSignatureAnalysis(packageSignatureAnalysis)
        }
    }

    private fun StringBuilder.appendPackageSignatureAnalysis(analysis: PackageSignatureAnalysis) {
        appendLine(resources.labelSignatureAnalysisIssues)
        appendIssueList(resources.labelSignatureVerificationFailedFiles, analysis.verificationFailedFiles)
        appendIssueList(resources.labelSignatureSplitMismatchFiles, analysis.splitSignatureMismatchFiles)
        appendIssueList(resources.labelSignatureDuplicateSplitNames, analysis.duplicateSplitNames)
        trimTrailingWhitespace()
    }

    private fun StringBuilder.appendIssueList(label: String, values: List<String>) {
        if (values.isEmpty()) return
        appendLine("- $label")
        values.forEach { appendLine("  - $it") }
    }

    private fun StringBuilder.appendSignatureInfo(title: String, info: AppSignatureInfo) {
        appendLine(title)
        if (info.verifiedSchemes.isNotEmpty()) {
            appendLine("${resources.labelSignatureSchemes}: ${info.verifiedSchemes.joinToString(" + ")}")
        }
        if (info.declaredSchemes.isNotEmpty()) {
            appendLine("${resources.labelSignatureDeclaredSchemes}: ${info.declaredSchemes.joinToString(" + ")}")
        }
        val showSigningCertificateHistory = info.shouldShowSigningCertificateHistory()
        val historyContainsCurrentSigner = info.signerSha256Set.all { sha256 ->
            sha256 in info.signingCertificateHistorySha256Set
        }
        when {
            showSigningCertificateHistory && historyContainsCurrentSigner -> {
                appendSigningCertificateHistory(info)
            }

            info.certificates.isEmpty() -> {
                appendLine(resources.labelSignatureNoCertificates)
                if (showSigningCertificateHistory) {
                    appendLine()
                    appendSigningCertificateHistory(info)
                }
            }

            else -> {
                appendCurrentCertificates(info)
                if (showSigningCertificateHistory) {
                    appendLine()
                    appendSigningCertificateHistory(info)
                }
            }
        }

        info.sourceStampInfo?.let { stamp ->
            appendLine()
            appendSourceStampInfo(stamp)
        }

        val visibleWarnings = info.userVisibleWarnings()
        if (visibleWarnings.isNotEmpty()) {
            appendLine()
            appendLine(resources.labelSignatureWarnings)
            visibleWarnings.forEach { appendLine("- $it") }
        }

        if (info.errors.isNotEmpty()) {
            appendLine()
            appendLine(resources.labelSignatureErrors)
            info.errors.forEach { appendLine("- $it") }
        }

        trimTrailingWhitespace()
    }

    private fun StringBuilder.appendSourceStampInfo(stamp: SourceStampInfo) {
        appendLine(resources.labelSignatureSourceStamp)
        val status = when (stamp.verificationStatus) {
            SourceStampVerificationStatus.UNVERIFIED -> resources.textSourceStampUnverified
            SourceStampVerificationStatus.VERIFIED -> resources.textSourceStampVerified
            SourceStampVerificationStatus.FAILED -> resources.textSourceStampFailed
            SourceStampVerificationStatus.CERTIFICATE_MISMATCH -> resources.textSourceStampCertificateMismatch
            SourceStampVerificationStatus.VERIFICATION_ERROR -> resources.textSourceStampVerificationError
        }
        appendLine("${resources.labelSignatureSourceStampStatus}: $status")
        stamp.timestampEpochSeconds?.takeIf { it > 0L }?.let { timestamp ->
            runCatching {
                STAMP_TIME_FORMATTER.format(Instant.ofEpochSecond(timestamp))
            }.getOrNull()?.let { formatted ->
                appendLine("${resources.labelSignatureSourceStampTimestamp}: $formatted")
            }
        }
        stamp.sha256?.takeIf { it.isNotBlank() && it != stamp.certificate?.sha256 }?.let { digest ->
            appendLine("${resources.labelSignatureSourceStampSha256}: ${digest.formatDigestForDisplay()}")
        }
        stamp.certificate?.let { certificate ->
            appendCertificateDetails(resources.labelSignatureSourceStampCertificate, certificate)
        }
        if (stamp.certificateLineage.isNotEmpty() &&
            (stamp.certificateLineage.size > 1 || stamp.certificateLineage.single().sha256 != stamp.certificate?.sha256)
        ) {
            appendLine()
            appendLine(resources.labelSignatureSourceStampLineage)
            stamp.certificateLineage.forEachIndexed { index, certificate ->
                if (index > 0) appendLine()
                appendCertificateDetails("${resources.labelSignatureCertificate} ${index + 1}", certificate)
            }
        }
        appendStampMessages(resources.labelSignatureInformation, stamp.infoMessages)
        appendStampMessages(resources.labelSignatureWarnings, stamp.warnings)
        appendStampMessages(resources.labelSignatureErrors, stamp.errors)
    }

    private fun StringBuilder.appendStampMessages(title: String, messages: List<String>) {
        if (messages.isEmpty()) return
        appendLine()
        appendLine(title)
        messages.forEach { appendLine("- $it") }
    }

    private fun StringBuilder.appendCurrentCertificates(info: AppSignatureInfo) {
        if (info.isHybrid) {
            info.hybridClassicalCertificate?.let {
                appendCertificateDetails(resources.labelSignatureHybridClassical, it)
                appendLine()
            }
        }
        info.certificates.forEachIndexed { index, certificate ->
            if (index > 0) appendLine()
            val label = if (info.isHybrid) {
                resources.labelSignatureHybridPqc
            } else if (info.certificates.size == 1) {
                resources.labelSignatureCurrentCertificate
            } else {
                "${resources.labelSignatureCurrentCertificate} ${index + 1}"
            }
            appendCertificateDetails(label, certificate)
        }
    }

    private fun StringBuilder.appendSigningCertificateHistory(info: AppSignatureInfo) {
        appendLine(resources.labelSignatureCertificateLineage)
        info.signingCertificateHistory.forEachIndexed { index, certificate ->
            if (index > 0) appendLine()
            val currentMarker = when {
                certificate.sha256 == info.hybridClassicalCertificate?.sha256 -> " (${resources.labelSignatureHybridClassical})"
                info.isHybrid && certificate.sha256 in info.signerSha256Set -> " (${resources.labelSignatureHybridPqc})"
                certificate.sha256 in info.signerSha256Set -> " (${resources.labelSignatureCurrentMarker})"
                else -> ""
            }
            appendCertificateDetails(
                "${resources.labelSignatureLineageCertificate} ${index + 1}$currentMarker",
                certificate,
            )
        }
    }

    private fun StringBuilder.appendCertificateDetails(title: String, certificate: SignatureCertificateInfo) {
        appendLine(title)
        appendLine("${resources.labelSignatureSha256}: ${certificate.sha256.formatDigestForDisplay()}")
        appendLine("${resources.labelSignatureSha1}: ${certificate.sha1.formatDigestForDisplay()}")
        appendLine("${resources.labelSignatureSubject}: ${certificate.subject}")
        appendLine("${resources.labelSignatureIssuer}: ${certificate.issuer}")
        appendLine("${resources.labelSignatureValidFrom}: ${certificate.validFrom.orEmpty()}")
        appendLine("${resources.labelSignatureValidUntil}: ${certificate.validUntil.orEmpty()}")
        certificate.publicKeyAlgorithm?.let {
            appendLine("${resources.labelSignaturePublicKeyAlgorithm}: $it")
        }
        certificate.signatureAlgorithm?.let {
            appendLine("${resources.labelSignatureAlgorithm}: $it")
        }
    }

    private fun AppSignatureInfo.shouldShowSigningCertificateHistory(): Boolean {
        if (signingCertificateHistory.isEmpty()) return false
        return signingCertificateHistorySha256Set != signerSha256Set ||
            signingCertificateHistory.size > certificates.size
    }

    private fun AppSignatureInfo.userVisibleWarnings(): List<String> = warnings.filterNot { warning ->
        warning.contains("not protected by signature", ignoreCase = true) &&
            warning.contains("META-INF/", ignoreCase = true)
    }

    private fun StringBuilder.trimTrailingWhitespace() {
        while (isNotEmpty() && this[length - 1].isWhitespace()) {
            deleteCharAt(length - 1)
        }
    }

    private fun String.formatDigestForDisplay(): String = if (length % 2 == 0 && all {
            it.isDigit() || it.lowercaseChar() in 'a'..'f'
        }
    ) {
        chunked(2).joinToString(":") { it.uppercase() }
    } else {
        this
    }

    private companion object {
        val STAMP_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
            .withZone(ZoneOffset.UTC)
    }
}
