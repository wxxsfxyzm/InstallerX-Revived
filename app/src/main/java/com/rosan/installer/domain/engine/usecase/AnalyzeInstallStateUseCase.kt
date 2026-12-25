// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.InstalledAppInfo
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.packageinfo.PackageIdentityStatus
import com.rosan.installer.domain.engine.model.packageinfo.SignatureMatchStatus
import com.rosan.installer.domain.engine.model.packageinfo.SignatureVerificationStatus
import com.rosan.installer.domain.engine.model.packageinfo.SigningBlockCertificateStatus
import com.rosan.installer.domain.engine.model.packageinfo.aospSigningKeys
import com.rosan.installer.domain.engine.model.packageinfo.selectedSigningBlockCertificateStatus
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.model.state.DomainInstallState
import com.rosan.installer.domain.engine.model.state.InstallActionType
import com.rosan.installer.domain.engine.model.state.InstallNotice
import com.rosan.installer.domain.engine.model.state.SignatureNoticeDetails

class AnalyzeInstallStateUseCase {

    /**
     * Analyzes the installation state purely based on business rules.
     * Using the 'invoke' operator allows calling this use case as a function.
     */
    operator fun invoke(
        currentPackage: PackageAnalysisResult,
        entityToInstall: AppEntity.BaseEntity?,
        primaryEntity: AppEntity?,
        isSplitUpdateMode: Boolean,
        containerType: DataType?,
        systemArch: Architecture,
        systemSdkInt: Int,
        checkOplusOsdk: Boolean = false,
        deviceOplusOsdkVersion: String? = null,
        checkAppSignature: Boolean = true,
        showSignatureInfoOnMatch: Boolean = false,
        showSignatureDetails: Boolean = false,
        detectXposedModule: Boolean = true,
        dangerousPermissions: Set<String> = emptySet(),
    ): DomainInstallState {
        val oldInfo = currentPackage.installedAppInfo
        val notices = mutableListOf<InstallNotice>()
        var actionType = InstallActionType.INSTALL

        // 1. Determine Action Type and Downgrade Warning
        if (entityToInstall != null && oldInfo != null) {
            when {
                entityToInstall.versionCode > oldInfo.versionCode -> {
                    actionType = InstallActionType.UPGRADE
                }

                entityToInstall.versionCode < oldInfo.versionCode -> {
                    notices.add(InstallNotice.Downgrade)
                    actionType = InstallActionType.DOWNGRADE_INSTALL_ANYWAY
                }

                oldInfo.isArchived -> {
                    actionType = InstallActionType.UNARCHIVE
                }

                entityToInstall.versionName == oldInfo.versionName -> {
                    actionType = InstallActionType.REINSTALL
                }
            }
        }

        // 2. Check Signature Status
        if (checkAppSignature && containerType.supportsApkSignatureAnalysis()) {
            val signatureAnalysis = currentPackage.signatureAnalysis
            val hasPackageSignatureIssues = signatureAnalysis.hasIssues
            val pendingSignatureInfo = entityToInstall?.signatureInfo
                ?: (primaryEntity as? AppEntity.BaseEntity)?.signatureInfo
            val fullSignatureNoticeDetails = SignatureNoticeDetails(
                pendingSignatureInfo = pendingSignatureInfo,
                installedSignatureInfo = currentPackage.installedAppInfo?.signatureInfo,
                packageSignatureAnalysis = signatureAnalysis,
            )
            val signatureNoticeDetails = fullSignatureNoticeDetails.takeIf { showSignatureDetails }

            val aospKeys = buildSet {
                for (entity in currentPackage.appEntities) {
                    if (!entity.selected) continue
                    val signature = when (val app = entity.app) {
                        is AppEntity.BaseEntity -> app.signatureInfo
                        is AppEntity.SplitEntity -> app.signatureInfo
                        else -> null
                    }
                    signature?.aospSigningKeys()?.let { addAll(it) }
                }
            }
            if (aospKeys.isNotEmpty()) notices.add(InstallNotice.AospSignature(aospKeys))

            if (pendingSignatureInfo?.verificationStatus == SignatureVerificationStatus.SIGNING_BLOCK_ONLY) {
                notices.add(
                    0,
                    InstallNotice.SigningBlockOnly(
                        certificateStatus = currentPackage.selectedSigningBlockCertificateStatus()
                            ?: SigningBlockCertificateStatus.UNKNOWN,
                        details = signatureNoticeDetails,
                    ),
                )
            } else if (!currentPackage.signatureCheckPerformed) {
                // Signature analysis was unavailable or disabled for this source.
            } else if (isSplitUpdateMode) {
                if (hasPackageSignatureIssues) {
                    notices.add(
                        0,
                        InstallNotice.SignatureSummary(
                            status = SignatureMatchStatus.UNKNOWN_ERROR,
                            details = signatureNoticeDetails,
                            hasPackageSignatureIssues = true,
                        ),
                    )
                }
            } else {
                when (currentPackage.signatureMatchStatus) {
                    SignatureMatchStatus.NOT_INSTALLED -> {
                        if (showSignatureInfoOnMatch || hasPackageSignatureIssues) {
                            notices.add(
                                InstallNotice.SignatureSummary(
                                    status = currentPackage.signatureMatchStatus,
                                    details = signatureNoticeDetails,
                                    hasPackageSignatureIssues = hasPackageSignatureIssues,
                                ),
                            )
                        }
                    }

                    SignatureMatchStatus.MATCH -> {
                        if (showSignatureInfoOnMatch || hasPackageSignatureIssues) {
                            notices.add(
                                InstallNotice.SignatureSummary(
                                    status = currentPackage.signatureMatchStatus,
                                    details = signatureNoticeDetails,
                                    hasPackageSignatureIssues = hasPackageSignatureIssues,
                                ),
                            )
                        }
                    }

                    SignatureMatchStatus.ROTATION_COMPATIBLE,
                    SignatureMatchStatus.CANDIDATE_ROTATION_UNCONFIRMED,
                    -> {
                        notices.add(
                            0,
                            InstallNotice.SignatureSummary(
                                status = currentPackage.signatureMatchStatus,
                                details = signatureNoticeDetails,
                                hasPackageSignatureIssues = hasPackageSignatureIssues,
                            ),
                        )
                    }

                    SignatureMatchStatus.MISMATCH -> {
                        notices.add(
                            0,
                            InstallNotice.SignatureMismatch(
                                details = signatureNoticeDetails,
                                hasPackageSignatureIssues = hasPackageSignatureIssues,
                            ),
                        )
                        actionType = InstallActionType.SIGNATURE_MISMATCH_INSTALL_ANYWAY
                    }

                    SignatureMatchStatus.UNKNOWN_ERROR -> {
                        notices.add(
                            0,
                            InstallNotice.SignatureUnknown(
                                details = signatureNoticeDetails,
                                hasPackageSignatureIssues = hasPackageSignatureIssues,
                            ),
                        )
                    }
                }
            }
        }

        // 3. Check Min SDK
        val newMinSdk = entityToInstall?.minSdk?.toIntOrNull()
        if (newMinSdk != null && newMinSdk > systemSdkInt) {
            notices.add(0, InstallNotice.SdkIncompatible)
        }

        val isOplusOsdkIncompatible = checkOplusOsdk &&
            entityToInstall?.sourceType == DataType.APK &&
            isOplusOsdkIncompatible(entityToInstall.minOsdkVersion, deviceOplusOsdkVersion)
        if (isOplusOsdkIncompatible) {
            notices.add(
                0,
                InstallNotice.OplusOsdkIncompatible(
                    required = requireNotNull(entityToInstall.minOsdkVersion),
                    device = requireNotNull(deviceOplusOsdkVersion),
                ),
            )
        }

        // 4. Check Architecture Compatibility
        val appArch = (primaryEntity as? AppEntity.BaseEntity)?.arch
        if (appArch != null && appArch != Architecture.NONE && appArch != Architecture.UNKNOWN) {
            val isSys64 = systemArch.is64Bit
            val isApp32 = appArch.is32Bit

            if (isSys64 && isApp32) {
                notices.add(InstallNotice.Arch32On64)
            }

            val sysIsArm = systemArch in listOf(Architecture.ARM64, Architecture.ARM, Architecture.ARMEABI)
            val appIsX86 = appArch == Architecture.X86 || appArch == Architecture.X86_64
            val sysIsX86 = systemArch == Architecture.X86_64 || systemArch == Architecture.X86
            val appIsArm = appArch == Architecture.ARM || appArch == Architecture.ARM64 || appArch == Architecture.ARMEABI

            if ((sysIsArm && appIsX86) || (sysIsX86 && appIsArm)) {
                notices.add(0, InstallNotice.Emulated(appArch, systemArch))
            }
        }

        // 4b. Show the native architectures contained in the selected files, so a
        // 64-bit-only, 32-bit-only, universal, or native-free package is visible
        // before installing instead of only warning about the 32-bit case.
        val selectedApps = currentPackage.appEntities
            .filter { it.selected }
            .map { it.app }
            .filter { it !is AppEntity.DexMetadataEntity && it !is AppEntity.ModuleEntity }
        if (selectedApps.isNotEmpty()) {
            val architectures = selectedApps.flatMap { it.architectures }.toSet()
            // Unparsed feature splits can still ship native libraries. Treating an
            // empty ABI set as "no native code" would warn that an update dropped
            // the installed architecture when the libraries simply were not read.
            val nativeLibrariesUnknown = selectedApps.any { app ->
                app is AppEntity.SplitEntity &&
                    !app.architecturesParsed &&
                    app.architectures.isEmpty()
            }
            val hasNoNativeLibraries = architectures.isEmpty() &&
                !nativeLibrariesUnknown &&
                selectedApps.any { it is AppEntity.BaseEntity && it.arch == Architecture.NONE }
            if (architectures.isNotEmpty() || hasNoNativeLibraries) {
                notices.add(
                    InstallNotice.ArchitectureInfo(
                        architectures = architectures,
                        // A split-only update keeps the installed base and its other
                        // splits, so the selected files are not the resulting ABI set.
                        // Keep-data uninstalls and archived packages are inactive, so
                        // they must not trigger an architecture-changed warning.
                        installedArch = when {
                            isSplitUpdateMode -> null
                            oldInfo == null || oldInfo.isUninstalled || oldInfo.isArchived -> null
                            else -> oldInfo.architecture
                        },
                        nativeLibrariesUnknown = nativeLibrariesUnknown,
                    ),
                )
            }
        }

        // 4c. Show permission changes compared with the installed app. A null
        // pending permission list means the manifest was not parsed (for example
        // a bundle base taken from container metadata), so no diff is claimed.
        val pendingPermissions = entityToInstall?.permissions
        if (oldInfo != null && !oldInfo.isUninstalled && !oldInfo.isArchived && pendingPermissions != null) {
            val pending = pendingPermissions.toSet()
            val installed = oldInfo.permissions.toSet()
            val added = (pending - installed).sorted()
            // The platform adds some permissions implicitly for legacy target SDKs;
            // those are in the installed list without being declared, so claiming
            // them as removed would report a change that did not happen
            val implicit = implicitPermissions(
                targetSdk = entityToInstall.targetSdk?.toIntOrNull(),
                minSdk = entityToInstall.minSdk?.toIntOrNull(),
                pending = pending,
                systemSdkInt = systemSdkInt,
            )
            val removed = (installed - pending - implicit - oldInfo.implicitPermissions.toSet()).sorted()
            if (added.isNotEmpty() || removed.isNotEmpty()) {
                notices.add(
                    InstallNotice.PermissionChanges(
                        added = added,
                        removed = removed,
                        addedDangerous = added.filter {
                            it in dangerousPermissions || it in entityToInstall.declaredDangerousPermissions
                        },
                    ),
                )
            }
        }

        // 5. Check Package Identity
        if (currentPackage.identityStatus == PackageIdentityStatus.IDENTICAL) {
            notices.add(InstallNotice.Identical)
        }

        // 6. Check Xposed Module Info
        if (detectXposedModule) {
            val xposedInfo = (primaryEntity as? AppEntity.BaseEntity)?.xposedInfo
            if (xposedInfo != null) {
                notices.add(
                    InstallNotice.Xposed(
                        minApi = xposedInfo.minApi,
                        targetApi = xposedInfo.targetApi,
                        description = xposedInfo.description,
                    ),
                )
            }
        }

        return DomainInstallState(actionType, notices, isOplusOsdkIncompatible)
    }

    // Split permissions are only implicit while the pending manifest still
    // requests the source permission they were split from. If the source is
    // gone too, the split permission really is being removed and must be
    // reported. Rules mirror AOSP platform.xml split-permission entries as
    // validated by CTS SplitPermissionsSystemTest, including the Bluetooth
    // legacy-translation rules in both directions below target 31 and
    // READ_PRIVILEGED_PHONE_STATE -> READ_PHONE_STATE: source -> implicit
    // permissions, applicable below the split target SDK (null = no target
    // limit). Applied transitively, so for example WRITE_EXTERNAL_STORAGE
    // also implies the READ_MEDIA_* splits. Feature-flag-dependent health
    // splits (BODY_SENSORS -> health.READ_HEART_RATE and similar) are
    // deliberately excluded: they are not unconditional platform behavior,
    // so claiming them could hide a real removal.
    private fun implicitPermissions(
        targetSdk: Int?,
        minSdk: Int?,
        pending: Set<String>,
        systemSdkInt: Int,
    ): Set<String> {
        // Platform behavior: a missing targetSdkVersion defaults to minSdkVersion
        val effectiveTargetSdk = targetSdk ?: minSdk ?: return emptySet()
        val implicit = mutableSetOf<String>()
        // Granted implicitly to every legacy-target app on Android 13+, no source permission
        if (systemSdkInt >= 33 && effectiveTargetSdk <= 32) {
            implicit += "android.permission.POST_NOTIFICATIONS"
        }
        var changed = true
        while (changed) {
            changed = false
            val sources = pending + implicit
            for ((source, splitTargetSdk, introducedInSdk, generated) in SPLIT_PERMISSIONS) {
                if (source in sources &&
                    systemSdkInt >= introducedInSdk &&
                    (splitTargetSdk == null || effectiveTargetSdk < splitTargetSdk) &&
                    implicit.addAll(generated)
                ) {
                    changed = true
                }
            }
        }
        return implicit
    }

    private data class SplitPermissionRule(
        val source: String,
        val splitTargetSdk: Int?,
        val introducedInSdk: Int,
        val generated: List<String>,
    )

    private companion object {
        val SPLIT_PERMISSIONS = listOf(
            SplitPermissionRule(
                "android.permission.ACCESS_FINE_LOCATION",
                null,
                1,
                listOf("android.permission.ACCESS_COARSE_LOCATION"),
            ),
            SplitPermissionRule(
                "android.permission.WRITE_EXTERNAL_STORAGE",
                null,
                1,
                listOf("android.permission.READ_EXTERNAL_STORAGE"),
            ),
            SplitPermissionRule(
                "android.permission.READ_PRIVILEGED_PHONE_STATE",
                null,
                1,
                listOf("android.permission.READ_PHONE_STATE"),
            ),
            SplitPermissionRule(
                "android.permission.READ_CONTACTS",
                16,
                16,
                listOf("android.permission.READ_CALL_LOG"),
            ),
            SplitPermissionRule(
                "android.permission.WRITE_CONTACTS",
                16,
                16,
                listOf("android.permission.WRITE_CALL_LOG"),
            ),
            SplitPermissionRule(
                "android.permission.ACCESS_FINE_LOCATION",
                29,
                29,
                listOf("android.permission.ACCESS_BACKGROUND_LOCATION"),
            ),
            SplitPermissionRule(
                "android.permission.ACCESS_COARSE_LOCATION",
                29,
                29,
                listOf("android.permission.ACCESS_BACKGROUND_LOCATION"),
            ),
            SplitPermissionRule(
                "android.permission.READ_EXTERNAL_STORAGE",
                29,
                29,
                listOf("android.permission.ACCESS_MEDIA_LOCATION"),
            ),
            SplitPermissionRule(
                "android.permission.WRITE_EXTERNAL_STORAGE",
                29,
                29,
                listOf("android.permission.ACCESS_MEDIA_LOCATION"),
            ),
            SplitPermissionRule(
                "android.permission.BLUETOOTH",
                31,
                31,
                listOf(
                    "android.permission.BLUETOOTH_SCAN",
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH_ADVERTISE",
                ),
            ),
            SplitPermissionRule(
                "android.permission.BLUETOOTH_ADMIN",
                31,
                31,
                listOf(
                    "android.permission.BLUETOOTH_SCAN",
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH_ADVERTISE",
                ),
            ),
            SplitPermissionRule(
                "android.permission.BLUETOOTH_CONNECT",
                31,
                31,
                listOf(
                    "android.permission.BLUETOOTH",
                    "android.permission.BLUETOOTH_ADMIN",
                ),
            ),
            SplitPermissionRule(
                "android.permission.BLUETOOTH_SCAN",
                31,
                31,
                listOf(
                    "android.permission.BLUETOOTH",
                    "android.permission.BLUETOOTH_ADMIN",
                ),
            ),
            SplitPermissionRule(
                "android.permission.BODY_SENSORS",
                33,
                33,
                listOf("android.permission.BODY_SENSORS_BACKGROUND"),
            ),
            SplitPermissionRule(
                "android.permission.READ_EXTERNAL_STORAGE",
                33,
                33,
                listOf(
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO",
                ),
            ),
            SplitPermissionRule(
                "android.permission.WRITE_EXTERNAL_STORAGE",
                33,
                33,
                listOf(
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO",
                ),
            ),
            SplitPermissionRule(
                "android.permission.ACCESS_MEDIA_LOCATION",
                null,
                34,
                listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            ),
            SplitPermissionRule(
                "android.permission.READ_MEDIA_IMAGES",
                null,
                34,
                listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            ),
            SplitPermissionRule(
                "android.permission.READ_MEDIA_VIDEO",
                null,
                34,
                listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            ),
        )
    }

    private fun DataType?.supportsApkSignatureAnalysis() = when (this) {
        DataType.APK,
        DataType.APKS,
        DataType.APKM,
        DataType.XAPK,
        DataType.MULTI_APK,
        DataType.MULTI_APK_ZIP,
        -> true

        else -> false
    }
}

/**
 * Dangerous-permission classification is only needed for permissions an
 * active update adds. Fresh installs, unchanged updates, and inactive
 * keep-data or archived packages never consult the platform set.
 */
fun permissionsNeedingDangerousClassification(
    entityToInstall: AppEntity.BaseEntity?,
    installedAppInfo: InstalledAppInfo?,
): List<String> {
    val pending = entityToInstall?.permissions ?: return emptyList()
    val installed = installedAppInfo ?: return emptyList()
    if (installed.isUninstalled || installed.isArchived) return emptyList()
    val installedPermissions = installed.permissions.toSet()
    return pending.filter { it !in installedPermissions }
}
