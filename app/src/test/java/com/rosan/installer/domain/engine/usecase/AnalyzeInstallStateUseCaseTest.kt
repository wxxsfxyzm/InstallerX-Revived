// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.core.device.model.Architecture
import com.rosan.installer.domain.engine.model.install.SessionMode
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.AppSignatureInfo
import com.rosan.installer.domain.engine.model.packageinfo.InstalledAppInfo
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.packageinfo.PackageIdentityStatus
import com.rosan.installer.domain.engine.model.packageinfo.SignatureMatchStatus
import com.rosan.installer.domain.engine.model.packageinfo.SignatureVerificationStatus
import com.rosan.installer.domain.engine.model.packageinfo.SigningBlockCertificateStatus
import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.engine.model.state.DomainInstallState
import com.rosan.installer.domain.engine.model.state.InstallActionType
import com.rosan.installer.domain.engine.model.state.InstallNotice
import com.rosan.installer.domain.engine.permission.FallbackSplitPermissionRules
import com.rosan.installer.domain.engine.provider.SplitPermissionRulesProvider
import com.rosan.installer.domain.session.model.SelectInstallEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AnalyzeInstallStateUseCaseTest {
    @Test
    fun `AOSP badge is shown even when ordinary matching signature details are hidden`() {
        val signature = aospSignature()
        val entities = listOf(SelectInstallEntity(aospBase(signature), true))
        val result = analyzeAosp(entities)
        assertEquals(listOf(InstallNotice.AospSignature(setOf("testkey"))), result.notices)
        assertEquals(InstallActionType.INSTALL, result.actionType)
        val matching = analyzeAosp(entities, installedSignature = signature, signatureMatchStatus = SignatureMatchStatus.MATCH)
        assertEquals(listOf(InstallNotice.AospSignature(setOf("testkey"))), matching.notices)
        assertEquals(InstallActionType.REINSTALL, matching.actionType)
    }

    @Test
    fun `AOSP badge follows selected APKs and includes split only installs without duplication`() {
        val base = aospBase(aospSignature())
        val split = AppEntity.SplitEntity(
            base.packageName,
            DataEntity.FileEntity("config.apk"),
            "config.test",
            "36",
            "28",
            null,
            size = 0,
            signatureInfo = aospSignature(),
        )
        for ((selectBase, selectSplit, expectedCount) in listOf(Triple(true, true, 1), Triple(false, true, 1), Triple(false, false, 0))) {
            val result = analyzeAosp(listOf(SelectInstallEntity(base, selectBase), SelectInstallEntity(split, selectSplit)))
            assertEquals(expectedCount, result.notices.count { it is InstallNotice.AospSignature })
            if (expectedCount > 0) assertEquals(setOf("testkey"), assertIs<InstallNotice.AospSignature>(result.notices.single()).keyNames)
        }
        val customSplit = split.copy(signatureInfo = aospSignature().copy(signerSha256Set = setOf("private-signer")))
        val customResult = analyzeAosp(listOf(SelectInstallEntity(base, false), SelectInstallEntity(customSplit, true)))
        assertFalse(customResult.notices.any { it is InstallNotice.AospSignature })
        val platformSplit = split.copy(
            signatureInfo = aospSignature().copy(signerSha256Set = setOf("c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8")),
        )
        val combined = analyzeAosp(listOf(SelectInstallEntity(base, true), SelectInstallEntity(platformSplit, true)))
        assertEquals(setOf("testkey", "platform"), assertIs<InstallNotice.AospSignature>(combined.notices.single()).keyNames)
    }

    @Test
    fun `disabled analysis and installed app certificates cannot produce an AOSP badge`() {
        val aosp = aospSignature()
        val pending = listOf(SelectInstallEntity(aospBase(aosp), true))
        assertFalse(analyzeAosp(pending, checkSignature = false).notices.any { it is InstallNotice.AospSignature })
        val custom = listOf(SelectInstallEntity(aospBase(aosp.copy(signerSha256Set = setOf("private-signer"))), true))
        assertFalse(analyzeAosp(custom, installedSignature = aosp).notices.any { it is InstallNotice.AospSignature })
    }

    @Test
    fun `AOSP badge does not relax a signature mismatch`() {
        val pending = listOf(SelectInstallEntity(aospBase(aospSignature()), true))
        val custom = aospSignature().copy(signerSha256Set = setOf("private-signer"))
        val result = analyzeAosp(pending, installedSignature = custom)
        assertTrue(result.notices.any { it is InstallNotice.AospSignature })
        assertTrue(result.notices.any { it is InstallNotice.SignatureMismatch })
        assertEquals(InstallActionType.SIGNATURE_MISMATCH_INSTALL_ANYWAY, result.actionType)
    }

    @Test
    fun `Oplus OS SDK mismatch only blocks checked standalone APK`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app",
            sharedUserId = null,
            data = DataEntity.FileEntity("example.apk"),
            versionCode = 1,
            versionName = "1",
            label = "Example",
            icon = null,
            targetSdk = "36",
            minSdk = "28",
            minOsdkVersion = "15.1",
            sourceType = DataType.APK,
        )
        val currentPackage = PackageAnalysisResult(
            packageName = base.packageName,
            sessionMode = SessionMode.Single,
            appEntities = listOf(SelectInstallEntity(base, selected = true)),
            installedAppInfo = null,
            signatureCheckPerformed = false,
            signatureMatchStatus = SignatureMatchStatus.NOT_INSTALLED,
            identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
        )

        fun analyze(check: Boolean, device: String?) = AnalyzeInstallStateUseCase()(
            currentPackage = currentPackage,
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
            checkOplusOsdk = check,
            deviceOplusOsdkVersion = device,
        )

        val incompatible = analyze(true, "15.0")
        assertTrue(incompatible.isOplusOsdkIncompatible)
        assertEquals(InstallNotice.OplusOsdkIncompatible("15.1", "15.0"), incompatible.notices.single())
        assertFalse(analyze(false, "15.0").isOplusOsdkIncompatible)
        assertFalse(analyze(true, "15.1").isOplusOsdkIncompatible)
        assertFalse(analyze(true, null).isOplusOsdkIncompatible)
    }

    @Test
    fun `signing block declaration is informational and cannot produce mismatch action`() {
        val signatureInfo = AppSignatureInfo(
            verified = false,
            signerSha256Set = setOf("declared-signer"),
            certificates = emptyList(),
            declaredSchemes = listOf("V3"),
            verificationStatus = SignatureVerificationStatus.SIGNING_BLOCK_ONLY,
        )
        val base = AppEntity.BaseEntity(
            packageName = "example.app",
            sharedUserId = null,
            data = DataEntity.FileEntity("remote.apk"),
            versionCode = 1,
            versionName = "1",
            label = "Example",
            icon = null,
            targetSdk = "36",
            minSdk = "28",
            sourceType = DataType.APK,
            signatureInfo = signatureInfo,
        )
        val currentPackage = PackageAnalysisResult(
            packageName = base.packageName,
            sessionMode = SessionMode.Single,
            appEntities = listOf(SelectInstallEntity(base, selected = true)),
            installedAppInfo = null,
            signatureCheckPerformed = false,
            signatureMatchStatus = SignatureMatchStatus.MISMATCH,
            identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
        )

        val result = AnalyzeInstallStateUseCase()(
            currentPackage = currentPackage,
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = true,
            showSignatureDetails = false,
        )

        assertEquals(InstallActionType.INSTALL, result.actionType)
        assertEquals(1, result.notices.size)
        val notice = assertIs<InstallNotice.SigningBlockOnly>(result.notices.single())
        assertEquals(SigningBlockCertificateStatus.NOT_INSTALLED, notice.certificateStatus)
        assertEquals(null, notice.details)
    }

    @Test
    fun `fresh install without a signer declaration is unknown`() {
        val signatureInfo = AppSignatureInfo(
            verified = false,
            signerSha256Set = emptySet(),
            certificates = emptyList(),
            verificationStatus = SignatureVerificationStatus.SIGNING_BLOCK_ONLY,
        )
        val base = AppEntity.BaseEntity(
            packageName = "example.app",
            sharedUserId = null,
            data = DataEntity.FileEntity("remote.apk"),
            versionCode = 1,
            versionName = "1",
            label = "Example",
            icon = null,
            targetSdk = "36",
            minSdk = "28",
            sourceType = DataType.APK,
            signatureInfo = signatureInfo,
        )
        val currentPackage = PackageAnalysisResult(
            packageName = base.packageName,
            sessionMode = SessionMode.Single,
            appEntities = listOf(SelectInstallEntity(base, selected = true)),
            installedAppInfo = null,
            signatureCheckPerformed = false,
            signatureMatchStatus = SignatureMatchStatus.NOT_INSTALLED,
            identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
        )

        val result = AnalyzeInstallStateUseCase()(
            currentPackage = currentPackage,
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = true,
            showSignatureDetails = false,
        )

        val notice = assertIs<InstallNotice.SigningBlockOnly>(result.notices.single())
        assertEquals(SigningBlockCertificateStatus.UNKNOWN, notice.certificateStatus)
    }

    @Test
    fun `signing block summary compares certificates without exposing details`() {
        val cases = listOf(
            setOf("declared-signer") to SigningBlockCertificateStatus.MATCH,
            setOf("installed-signer") to SigningBlockCertificateStatus.UNKNOWN,
            emptySet<String>() to SigningBlockCertificateStatus.UNKNOWN,
        )

        cases.forEach { (installedSigners, expectedStatus) ->
            val pendingSignatureInfo = AppSignatureInfo(
                verified = false,
                signerSha256Set = setOf("declared-signer"),
                certificates = emptyList(),
                declaredSchemes = listOf("V3"),
                verificationStatus = SignatureVerificationStatus.SIGNING_BLOCK_ONLY,
            )
            val base = AppEntity.BaseEntity(
                packageName = "example.app",
                sharedUserId = null,
                data = DataEntity.FileEntity("remote.apk"),
                versionCode = 2,
                versionName = "2",
                label = "Example",
                icon = null,
                targetSdk = "36",
                minSdk = "28",
                sourceType = DataType.APK,
                signatureInfo = pendingSignatureInfo,
            )
            val installedSignatureInfo = AppSignatureInfo(
                verified = true,
                signerSha256Set = installedSigners,
                certificates = emptyList(),
            )
            val currentPackage = PackageAnalysisResult(
                packageName = base.packageName,
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, selected = true)),
                installedAppInfo = InstalledAppInfo(
                    packageName = base.packageName,
                    icon = null,
                    label = "Example",
                    versionCode = 1,
                    versionName = "1",
                    applicationInfo = null,
                    minSdk = 28,
                    targetSdk = 35,
                    signatureInfo = installedSignatureInfo,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MISMATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            )

            val result = AnalyzeInstallStateUseCase()(
                currentPackage = currentPackage,
                entityToInstall = base,
                primaryEntity = base,
                isSplitUpdateMode = false,
                containerType = DataType.APK,
                systemArch = Architecture.ARM64,
                systemSdkInt = 36,
                checkAppSignature = true,
                showSignatureDetails = false,
            )

            assertEquals(InstallActionType.UPGRADE, result.actionType)
            val notice = assertIs<InstallNotice.SigningBlockOnly>(result.notices.single())
            assertEquals(expectedStatus, notice.certificateStatus)
            assertEquals(null, notice.details)
        }
    }

    @Test
    fun `permission changes compare pending and installed permissions`() {
        fun analyze(
            pending: List<String>?,
            installed: List<String>,
            dangerous: Set<String> = emptySet(),
        ) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(
                    SelectInstallEntity(
                        AppEntity.BaseEntity(
                            packageName = "example.app", sharedUserId = null,
                            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
                            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
                            permissions = pending,
                        ),
                        true,
                    ),
                ),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 36,
                    permissions = installed,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
                label = "Example", icon = null, targetSdk = "36", minSdk = "28",
                permissions = pending,
            ),
            primaryEntity = null, isSplitUpdateMode = false,
            containerType = DataType.APK, systemArch = Architecture.ARM64, systemSdkInt = 36,
            checkAppSignature = false,
            dangerousPermissions = dangerous,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()

        val changes = analyze(
            pending = listOf("android.permission.INTERNET", "android.permission.SEND_SMS"),
            installed = listOf("android.permission.INTERNET", "android.permission.VIBRATE"),
            dangerous = setOf("android.permission.SEND_SMS"),
        ).single()
        assertEquals(listOf("android.permission.SEND_SMS"), changes.added)
        assertEquals(listOf("android.permission.VIBRATE"), changes.removed)
        assertEquals(listOf("android.permission.SEND_SMS"), changes.addedDangerous)

        assertTrue(
            analyze(
                pending = listOf("android.permission.INTERNET"),
                installed = listOf("android.permission.INTERNET"),
            ).isEmpty(),
        )
        // Unknown pending permissions (bundle metadata) must not claim a diff.
        assertTrue(analyze(pending = null, installed = listOf("android.permission.INTERNET")).isEmpty())
    }

    @Test
    fun `implicit installed permissions still implied by the pending manifest are not reported removed`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf("android.permission.ACCESS_FINE_LOCATION"),
        )
        val notices = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()
        assertTrue(notices.isEmpty())
    }

    @Test
    fun `permission changes ignore implicit legacy permissions and mark declared dangerous`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf(
                "android.permission.INTERNET",
                "android.permission.ACCESS_FINE_LOCATION",
                "example.app.permission.CUSTOM",
            ),
            declaredDangerousPermissions = setOf("example.app.permission.CUSTOM"),
        )
        val changes = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.INTERNET",
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                        "android.permission.POST_NOTIFICATIONS",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>().single()
        assertEquals(listOf("example.app.permission.CUSTOM"), changes.added)
        assertEquals(emptyList(), changes.removed)
        assertEquals(listOf("example.app.permission.CUSTOM"), changes.addedDangerous)
    }

    @Test
    fun `coarse-only legacy app does not report implicit background location removed`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf("android.permission.ACCESS_COARSE_LOCATION"),
        )
        val notices = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.ACCESS_COARSE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices
        assertTrue(notices.none { it is InstallNotice.PermissionChanges })
    }

    @Test
    fun `complete split permission mapping does not report implicit removals`() {
        fun notices(targetSdk: String, pending: List<String>, installed: List<String>) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(
                    SelectInstallEntity(
                        AppEntity.BaseEntity(
                            packageName = "example.app", sharedUserId = null,
                            data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                            versionName = "2", label = "Example", icon = null,
                            targetSdk = targetSdk, minSdk = "28", permissions = pending,
                        ),
                        true,
                    ),
                ),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28,
                    targetSdk.toInt(), permissions = installed,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = "28", permissions = pending,
            ),
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()

        // FINE -> COARSE has no target SDK limit
        assertTrue(
            notices(
                "36",
                listOf("android.permission.ACCESS_FINE_LOCATION"),
                listOf(
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                ),
            ).isEmpty(),
        )
        // WRITE -> READ -> READ_MEDIA_* applies transitively
        assertTrue(
            notices(
                "32",
                listOf("android.permission.WRITE_EXTERNAL_STORAGE"),
                listOf(
                    "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.READ_EXTERNAL_STORAGE",
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ).isEmpty(),
        )
        // BODY_SENSORS -> BODY_SENSORS_BACKGROUND below target 33
        assertTrue(
            notices(
                "32",
                listOf("android.permission.BODY_SENSORS"),
                listOf(
                    "android.permission.BODY_SENSORS",
                    "android.permission.BODY_SENSORS_BACKGROUND",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ).isEmpty(),
        )
        // Visual-media split has no target limit (CTS NO_TARGET): unchanged
        // updates at 33/34/35 must not report it removed
        for (sdk in listOf("33", "34", "35")) {
            assertTrue(
                notices(
                    sdk,
                    listOf("android.permission.READ_MEDIA_IMAGES"),
                    listOf(
                        "android.permission.READ_MEDIA_IMAGES",
                        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
                    ),
                ).isEmpty(),
            )
        }
        // Genuine removal of the source still reports both
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
            ),
            notices(
                "35",
                listOf("android.permission.CAMERA"),
                listOf(
                    "android.permission.CAMERA",
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
                ),
            ).single().removed,
        )
        // Bluetooth legacy translation below target 31: requesting the new
        // permission implicitly adds the legacy pair (CTS split rules)
        assertTrue(
            notices(
                "30",
                listOf("android.permission.BLUETOOTH_CONNECT"),
                listOf(
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH",
                    "android.permission.BLUETOOTH_ADMIN",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ).isEmpty(),
        )
        // At target 31 the legacy pair is really removed and must show
        assertEquals(
            listOf(
                "android.permission.BLUETOOTH",
                "android.permission.BLUETOOTH_ADMIN",
            ),
            notices(
                "31",
                listOf("android.permission.BLUETOOTH_CONNECT"),
                listOf(
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH",
                    "android.permission.BLUETOOTH_ADMIN",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ).single().removed,
        )
        // READ_CONTACTS -> READ_CALL_LOG below target 16
        assertTrue(
            notices(
                "15",
                listOf("android.permission.READ_CONTACTS"),
                listOf(
                    "android.permission.READ_CONTACTS",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ).isEmpty(),
        )
    }

    @Test
    fun `explicit removal of split permission source is reported`() {
        // Pending target 28 drops ACCESS_FINE_LOCATION, so the split
        // ACCESS_BACKGROUND_LOCATION really is removed too and must show
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf("android.permission.INTERNET"),
        )
        val changes = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.INTERNET",
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>().single()
        assertEquals(emptyList(), changes.added)
        assertEquals(
            listOf(
                "android.permission.ACCESS_BACKGROUND_LOCATION",
                "android.permission.ACCESS_FINE_LOCATION",
            ),
            changes.removed,
        )
    }

    @Test
    fun `implicit split permission is reported removed when its source is dropped`() {
        // Codex P2: dropping both location requests means the pending
        // manifest no longer implies the split location permissions, so they
        // must appear in removed. Implicit permissions that remain implied
        // stay suppressed.
        val pendingDropped = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf("android.permission.INTERNET"),
        )
        val dropped = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(pendingDropped, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.INTERNET",
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = pendingDropped,
            primaryEntity = pendingDropped,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>().single()
        assertEquals(emptyList(), dropped.added)
        assertEquals(
            listOf(
                "android.permission.ACCESS_BACKGROUND_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION",
                "android.permission.ACCESS_FINE_LOCATION",
            ),
            dropped.removed,
        )

        val pendingKept = pendingDropped.copy(
            permissions = listOf(
                "android.permission.INTERNET",
                "android.permission.ACCESS_FINE_LOCATION",
            ),
        )
        val kept = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(pendingKept, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 28,
                    permissions = listOf(
                        "android.permission.INTERNET",
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION",
                        "android.permission.ACCESS_BACKGROUND_LOCATION",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = pendingKept,
            primaryEntity = pendingKept,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()
        assertTrue(kept.isEmpty())
    }

    @Test
    fun `implicit permissions fall back to minSdk and respect the device SDK`() {
        fun notices(
            targetSdk: String?,
            minSdk: String,
            pending: List<String>,
            installed: List<String>,
            systemSdkInt: Int,
        ) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(
                    SelectInstallEntity(
                        AppEntity.BaseEntity(
                            packageName = "example.app", sharedUserId = null,
                            data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                            versionName = "2", label = "Example", icon = null,
                            targetSdk = targetSdk, minSdk = minSdk, permissions = pending,
                        ),
                        true,
                    ),
                ),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null,
                    minSdk.toInt(), targetSdk?.toInt() ?: minSdk.toInt(),
                    permissions = installed,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = minSdk, permissions = pending,
            ),
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = systemSdkInt,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()

        // Missing targetSdkVersion uses minSdk, so a legacy minSdk still implies POST_NOTIFICATIONS
        assertTrue(
            notices(
                targetSdk = null,
                minSdk = "28",
                pending = listOf("android.permission.INTERNET"),
                installed = listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
                systemSdkInt = 36,
            ).isEmpty(),
        )
        // POST_NOTIFICATIONS does not exist below API 33, so an explicit removal must show
        assertEquals(
            listOf("android.permission.POST_NOTIFICATIONS"),
            notices(
                targetSdk = "28",
                minSdk = "28",
                pending = listOf("android.permission.INTERNET"),
                installed = listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
                systemSdkInt = 32,
            ).single().removed,
        )
        // Background location splits were introduced in API 29
        assertEquals(
            listOf("android.permission.ACCESS_BACKGROUND_LOCATION"),
            notices(
                targetSdk = "28",
                minSdk = "28",
                pending = listOf("android.permission.ACCESS_FINE_LOCATION"),
                installed = listOf(
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
                systemSdkInt = 28,
            ).single().removed,
        )
    }

    @Test
    fun `dangerous permission lookup is limited to added permissions on active updates`() {
        val pending = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            permissions = listOf("android.permission.INTERNET", "android.permission.CAMERA"),
        )
        val installed = InstalledAppInfo(
            "example.app", null, "Example", 1, "1", null, 28, 36,
            permissions = listOf("android.permission.INTERNET"),
        )

        assertEquals(
            emptyList(),
            permissionsNeedingDangerousClassification(pending, null),
        )
        assertEquals(
            listOf("android.permission.CAMERA"),
            permissionsNeedingDangerousClassification(pending, installed),
        )
        assertEquals(
            emptyList(),
            permissionsNeedingDangerousClassification(
                pending,
                installed.copy(isUninstalled = true),
            ),
        )
        assertEquals(
            emptyList(),
            permissionsNeedingDangerousClassification(
                pending.copy(permissions = listOf("android.permission.INTERNET")),
                installed,
            ),
        )
    }

    @Test
    fun `platform body sensors heart rate split is not reported removed while still implied`() {
        // BODY_SENSORS -> health.READ_HEART_RATE is absent from the fallback
        // table. A device that enables the split must not treat the generated
        // permission as removed while the pending manifest still requests
        // BODY_SENSORS and the target SDK is below the split target.
        val healthSplit = SplitPermissionRule(
            source = "android.permission.BODY_SENSORS",
            splitTargetSdk = 36,
            generated = listOf("android.permission.health.READ_HEART_RATE"),
        )
        val rules = SplitPermissionRulesProvider {
            FallbackSplitPermissionRules.fallbackRules + healthSplit
        }

        fun notices(pending: List<String>, targetSdk: String = "35") = AnalyzeInstallStateUseCase(rules)(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(
                    SelectInstallEntity(
                        AppEntity.BaseEntity(
                            packageName = "example.app", sharedUserId = null,
                            data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                            versionName = "2", label = "Example", icon = null,
                            targetSdk = targetSdk, minSdk = "28", permissions = pending,
                        ),
                        true,
                    ),
                ),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, targetSdk.toInt(),
                    permissions = listOf(
                        "android.permission.BODY_SENSORS",
                        "android.permission.health.READ_HEART_RATE",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = "28", permissions = pending,
            ),
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>()

        assertTrue(
            notices(pending = listOf("android.permission.BODY_SENSORS")).isEmpty(),
        )
        assertEquals(
            listOf(
                "android.permission.BODY_SENSORS",
                "android.permission.health.READ_HEART_RATE",
            ),
            notices(pending = listOf("android.permission.INTERNET")).single().removed,
        )
        // Fallback rules alone would report the health split as removed even
        // when BODY_SENSORS is still requested.
        val fallbackOnly = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = emptyList(),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 35,
                    permissions = listOf(
                        "android.permission.BODY_SENSORS",
                        "android.permission.health.READ_HEART_RATE",
                    ),
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = "35", minSdk = "28",
                permissions = listOf("android.permission.BODY_SENSORS"),
            ),
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.PermissionChanges>().single()
        assertEquals(
            listOf("android.permission.health.READ_HEART_RATE"),
            fallbackOnly.removed,
        )
    }

    private fun aospSignature() = AppSignatureInfo(
        verified = true,
        signerSha256Set = setOf("a40da80a59d170caa950cf15c18c454d47a39b26989d8b640ecd745ba71bf5dc"),
        certificates = emptyList(),
    )

    private fun aospBase(signature: AppSignatureInfo) = AppEntity.BaseEntity(
        packageName = "example.app", sharedUserId = null, data = DataEntity.FileEntity("example.apk"),
        versionCode = 1, versionName = "1", label = "Example", icon = null, targetSdk = "36", minSdk = "28",
        sourceType = DataType.APK, signatureInfo = signature,
    )

    private fun analyzeAosp(
        entities: List<SelectInstallEntity>,
        checkSignature: Boolean = true,
        installedSignature: AppSignatureInfo? = null,
        signatureMatchStatus: SignatureMatchStatus = if (installedSignature == null) SignatureMatchStatus.NOT_INSTALLED else SignatureMatchStatus.MISMATCH,
    ): DomainInstallState {
        val base = entities.filter { it.selected }.map { it.app }.filterIsInstance<AppEntity.BaseEntity>().firstOrNull()
        val currentPackage = PackageAnalysisResult(
            packageName = "example.app",
            sessionMode = SessionMode.Single,
            appEntities = entities,
            installedAppInfo = installedSignature?.let {
                InstalledAppInfo("example.app", null, "Example", 1, "1", null, 28, 36, signatureInfo = it)
            },
            signatureCheckPerformed = true,
            signatureMatchStatus = signatureMatchStatus,
            identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
        )
        return AnalyzeInstallStateUseCase()(
            currentPackage = currentPackage,
            entityToInstall = base,
            primaryEntity = base ?: entities.firstOrNull { it.selected }?.app,
            isSplitUpdateMode = base == null,
            containerType = DataType.APKS,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = checkSignature,
        )
    }

    @Test
    fun `architecture notice aggregates selected base and split ABIs`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null, data = DataEntity.FileEntity("base.apk"),
            versionCode = 2, versionName = "2", label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            arch = Architecture.ARM64,
            architectures = setOf(Architecture.ARM64, Architecture.ARM),
            sourceType = DataType.APKS,
        )
        val split = AppEntity.SplitEntity(
            packageName = base.packageName,
            data = DataEntity.FileEntity("config.x86_64.apk"),
            splitName = "config.x86_64",
            targetSdk = "36",
            minSdk = "28",
            arch = null,
            configValue = "x86_64",
        )
        val installed = InstalledAppInfo(
            "example.app", null, "Example", 1, "1", null, 28, 36,
            architecture = Architecture.ARM64,
        )
        fun analyze(entities: List<SelectInstallEntity>, showArchitectureInfo: Boolean = true) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = base.packageName,
                sessionMode = SessionMode.Single,
                appEntities = entities,
                installedAppInfo = installed,
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APKS,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
            showArchitectureInfo = showArchitectureInfo,
        )

        val universal = analyze(listOf(SelectInstallEntity(base, true), SelectInstallEntity(split, false)))
        assertEquals(
            InstallNotice.ArchitectureInfo(setOf(Architecture.ARM64, Architecture.ARM), Architecture.ARM64),
            universal.notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single(),
        )

        val disabled = analyze(listOf(SelectInstallEntity(base, true)), showArchitectureInfo = false)
        assertTrue(disabled.notices.none { it is InstallNotice.ArchitectureInfo })

        val unscannedBase = base.copy(arch = null, architectures = emptySet())
        val partial = analyze(listOf(SelectInstallEntity(unscannedBase, true), SelectInstallEntity(split, true)))
            .notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single()
        assertEquals(setOf(Architecture.X86_64), partial.architectures)
        assertTrue(partial.nativeLibrariesUnknown)

        val withSplit = analyze(listOf(SelectInstallEntity(base, true), SelectInstallEntity(split, true)))
        assertEquals(
            setOf(Architecture.ARM64, Architecture.ARM, Architecture.X86_64),
            withSplit.notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single().architectures,
        )
    }

    @Test
    fun `split-only update does not claim architecture change`() {
        val split = AppEntity.SplitEntity(
            packageName = "example.app",
            data = DataEntity.FileEntity("config.armeabi_v7a.apk"),
            splitName = "config.armeabi_v7a",
            targetSdk = "36",
            minSdk = "28",
            arch = null,
            configValue = "armeabi-v7a",
        )
        val result = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(split, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 36,
                    architecture = Architecture.ARM64,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = null,
            primaryEntity = null,
            isSplitUpdateMode = true,
            containerType = DataType.APKS,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        )
        val notice = result.notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single()
        assertEquals(setOf(Architecture.ARM), notice.architectures)
        assertEquals(null, notice.installedArch)
    }

    @Test
    fun `architecture notice distinguishes no native code from unknown`() {
        fun analyze(arch: Architecture?) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(
                    SelectInstallEntity(
                        AppEntity.BaseEntity(
                            packageName = "example.app", sharedUserId = null,
                            data = DataEntity.FileEntity("base.apk"), versionCode = 1, versionName = "1",
                            label = "Example", icon = null, targetSdk = "36", minSdk = "28", arch = arch,
                        ),
                        true,
                    ),
                ),
                installedAppInfo = null,
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.NOT_INSTALLED,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = null,
            primaryEntity = null,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        )

        assertEquals(
            InstallNotice.ArchitectureInfo(emptySet(), null),
            analyze(Architecture.NONE).notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single(),
        )
        assertTrue(analyze(Architecture.UNKNOWN).notices.none { it is InstallNotice.ArchitectureInfo })
        assertTrue(analyze(null).notices.none { it is InstallNotice.ArchitectureInfo })
    }

    @Test
    fun `native-free update keeps installed architecture for warning`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            arch = Architecture.NONE,
        )
        val result = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 36,
                    architecture = Architecture.ARM64,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        )
        assertEquals(
            InstallNotice.ArchitectureInfo(emptySet(), Architecture.ARM64),
            result.notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single(),
        )
    }

    @Test
    fun `inactive keep-data or archived installs do not warn about architecture changes`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            arch = Architecture.ARM,
            architectures = setOf(Architecture.ARM),
        )
        fun analyze(uninstalled: Boolean, archived: Boolean) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = "example.app",
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 36,
                    architecture = Architecture.ARM64,
                    isUninstalled = uninstalled,
                    isArchived = archived,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APK,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single()

        assertEquals(null, analyze(uninstalled = true, archived = false).installedArch)
        assertEquals(null, analyze(uninstalled = false, archived = true).installedArch)
        assertEquals(Architecture.ARM64, analyze(uninstalled = false, archived = false).installedArch)
    }

    @Test
    fun `unparsed feature splits do not claim a native-free package`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            arch = Architecture.NONE,
        )
        val feature = AppEntity.SplitEntity(
            packageName = base.packageName,
            data = DataEntity.FileEntity("feature.apk"),
            splitName = "feature",
            targetSdk = "36",
            minSdk = "28",
            arch = null,
        )
        val installed = InstalledAppInfo(
            "example.app", null, "Example", 1, "1", null, 28, 36,
            architecture = Architecture.ARM64,
        )
        fun analyze(split: AppEntity.SplitEntity) = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = base.packageName,
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true), SelectInstallEntity(split, true)),
                installedAppInfo = installed,
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APKS,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.ArchitectureInfo>()

        assertTrue(analyze(feature).isEmpty())
        assertEquals(
            InstallNotice.ArchitectureInfo(setOf(Architecture.ARM64), Architecture.ARM64),
            analyze(
                feature.copy(
                    parsedArchitectures = setOf(Architecture.ARM64),
                    architecturesParsed = true,
                ),
            ).single(),
        )
        assertEquals(
            InstallNotice.ArchitectureInfo(emptySet(), Architecture.ARM64),
            analyze(feature.copy(architecturesParsed = true)).single(),
        )
    }

    @Test
    fun `unreadable selected split does not warn that a known base ABI changed`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "36", minSdk = "28",
            arch = Architecture.ARM64,
            architectures = setOf(Architecture.ARM64),
        )
        val feature = AppEntity.SplitEntity(
            packageName = base.packageName,
            data = DataEntity.FileEntity("feature.apk"),
            splitName = "feature",
            targetSdk = "36",
            minSdk = "28",
            arch = null,
        )
        val notice = AnalyzeInstallStateUseCase()(
            currentPackage = PackageAnalysisResult(
                packageName = base.packageName,
                sessionMode = SessionMode.Single,
                appEntities = listOf(SelectInstallEntity(base, true), SelectInstallEntity(feature, true)),
                installedAppInfo = InstalledAppInfo(
                    "example.app", null, "Example", 1, "1", null, 28, 36,
                    architecture = Architecture.ARM,
                ),
                signatureCheckPerformed = false,
                signatureMatchStatus = SignatureMatchStatus.MATCH,
                identityStatus = PackageIdentityStatus.NOT_APPLICABLE,
            ),
            entityToInstall = base,
            primaryEntity = base,
            isSplitUpdateMode = false,
            containerType = DataType.APKS,
            systemArch = Architecture.ARM64,
            systemSdkInt = 36,
            checkAppSignature = false,
        ).notices.filterIsInstance<InstallNotice.ArchitectureInfo>().single()

        assertEquals(setOf(Architecture.ARM64), notice.architectures)
        assertEquals(Architecture.ARM, notice.installedArch)
        assertTrue(notice.nativeLibrariesUnknown)
    }
}
