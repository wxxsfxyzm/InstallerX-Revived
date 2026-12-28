// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.InstalledAppInfo
import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule
import com.rosan.installer.domain.engine.model.source.DataEntity
import com.rosan.installer.domain.engine.permission.FallbackSplitPermissionRules
import com.rosan.installer.domain.engine.provider.SplitPermissionRulesProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AnalyzePermissionChangesUseCaseTest {
    @Test
    fun `permission changes compare pending and installed permissions`() {
        fun analyze(
            pending: List<String>?,
            installed: List<String>,
            dangerous: Set<String> = emptySet(),
        ) = AnalyzePermissionChangesUseCase()(
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
                label = "Example", icon = null, targetSdk = "36", minSdk = "28",
                permissions = pending,
            ),
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 36,
                permissions = installed,
            ),
            systemSdkInt = 36,
            dangerousPermissions = dangerous,
        )

        val changes = analyze(
            pending = listOf("android.permission.INTERNET", "android.permission.SEND_SMS"),
            installed = listOf("android.permission.INTERNET", "android.permission.VIBRATE"),
            dangerous = setOf("android.permission.SEND_SMS"),
        )!!
        assertEquals(listOf("android.permission.SEND_SMS"), changes.added)
        assertEquals(listOf("android.permission.VIBRATE"), changes.removed)
        assertEquals(listOf("android.permission.SEND_SMS"), changes.addedDangerous)

        assertNull(
            analyze(
                pending = listOf("android.permission.INTERNET"),
                installed = listOf("android.permission.INTERNET"),
            ),
        )
        // Unknown pending permissions (bundle metadata) must not claim a diff.
        assertNull(analyze(pending = null, installed = listOf("android.permission.INTERNET")))
    }

    @Test
    fun `implicit installed permissions still implied by the pending manifest are not reported removed`() {
        val base = AppEntity.BaseEntity(
            packageName = "example.app", sharedUserId = null,
            data = DataEntity.FileEntity("base.apk"), versionCode = 2, versionName = "2",
            label = "Example", icon = null, targetSdk = "28", minSdk = "28",
            permissions = listOf("android.permission.ACCESS_FINE_LOCATION"),
        )
        val notices = AnalyzePermissionChangesUseCase()(
            entityToInstall = base,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
            ),
            systemSdkInt = 36,
        )
        assertNull(notices)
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
        val changes = AnalyzePermissionChangesUseCase()(
            entityToInstall = base,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.INTERNET",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ),
            systemSdkInt = 36,
        )!!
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
        val notices = AnalyzePermissionChangesUseCase()(
            entityToInstall = base,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
            ),
            systemSdkInt = 36,
        )
        assertNull(notices)
    }

    @Test
    fun `complete split permission mapping does not report implicit removals`() {
        fun notices(targetSdk: String, pending: List<String>, installed: List<String>) = AnalyzePermissionChangesUseCase()(
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = "28", permissions = pending,
            ),
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28,
                targetSdk.toInt(), permissions = installed,
            ),
            systemSdkInt = 36,
        )

        // FINE -> COARSE has no target SDK limit
        assertNull(
            notices(
                "36",
                listOf("android.permission.ACCESS_FINE_LOCATION"),
                listOf(
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                ),
            ),
        )
        // WRITE -> READ -> READ_MEDIA_* applies transitively
        assertNull(
            notices(
                "32",
                listOf("android.permission.WRITE_EXTERNAL_STORAGE"),
                listOf(
                    "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.READ_EXTERNAL_STORAGE",
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ),
        )
        // BODY_SENSORS -> BODY_SENSORS_BACKGROUND below target 33
        assertNull(
            notices(
                "32",
                listOf("android.permission.BODY_SENSORS"),
                listOf(
                    "android.permission.BODY_SENSORS",
                    "android.permission.BODY_SENSORS_BACKGROUND",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ),
        )
        // Visual-media split has no target limit (CTS NO_TARGET): unchanged
        // updates at 33/34/35 must not report it removed
        for (sdk in listOf("33", "34", "35")) {
            assertNull(
                notices(
                    sdk,
                    listOf("android.permission.READ_MEDIA_IMAGES"),
                    listOf(
                        "android.permission.READ_MEDIA_IMAGES",
                        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
                    ),
                ),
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
            )!!.removed,
        )
        // Bluetooth legacy translation below target 31: requesting the new
        // permission implicitly adds the legacy pair (CTS split rules)
        assertNull(
            notices(
                "30",
                listOf("android.permission.BLUETOOTH_CONNECT"),
                listOf(
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH",
                    "android.permission.BLUETOOTH_ADMIN",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ),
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
            )!!.removed,
        )
        // READ_CONTACTS -> READ_CALL_LOG below target 16
        assertNull(
            notices(
                "15",
                listOf("android.permission.READ_CONTACTS"),
                listOf(
                    "android.permission.READ_CONTACTS",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.POST_NOTIFICATIONS",
                ),
            ),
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
        val changes = AnalyzePermissionChangesUseCase()(
            entityToInstall = base,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.INTERNET",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
            ),
            systemSdkInt = 36,
        )!!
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
        val dropped = AnalyzePermissionChangesUseCase()(
            entityToInstall = pendingDropped,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.INTERNET",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
            ),
            systemSdkInt = 36,
        )!!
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
        val kept = AnalyzePermissionChangesUseCase()(
            entityToInstall = pendingKept,
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 28,
                permissions = listOf(
                    "android.permission.INTERNET",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION",
                ),
            ),
            systemSdkInt = 36,
        )
        assertNull(kept)
    }

    @Test
    fun `implicit permissions fall back to minSdk and respect the device SDK`() {
        fun notices(
            targetSdk: String?,
            minSdk: String,
            pending: List<String>,
            installed: List<String>,
            systemSdkInt: Int,
        ) = AnalyzePermissionChangesUseCase()(
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = minSdk, permissions = pending,
            ),
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null,
                minSdk.toInt(), targetSdk?.toInt() ?: minSdk.toInt(),
                permissions = installed,
            ),
            systemSdkInt = systemSdkInt,
        )

        // Missing targetSdkVersion uses minSdk, so a legacy minSdk still implies POST_NOTIFICATIONS
        assertNull(
            notices(
                targetSdk = null,
                minSdk = "28",
                pending = listOf("android.permission.INTERNET"),
                installed = listOf("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS"),
                systemSdkInt = 36,
            ),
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
            )!!.removed,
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
            )!!.removed,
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

        fun notices(pending: List<String>, targetSdk: String = "35") = AnalyzePermissionChangesUseCase(rules)(
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = targetSdk, minSdk = "28", permissions = pending,
            ),
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, targetSdk.toInt(),
                permissions = listOf(
                    "android.permission.BODY_SENSORS",
                    "android.permission.health.READ_HEART_RATE",
                ),
            ),
            systemSdkInt = 36,
        )

        assertNull(
            notices(pending = listOf("android.permission.BODY_SENSORS")),
        )
        assertEquals(
            listOf(
                "android.permission.BODY_SENSORS",
                "android.permission.health.READ_HEART_RATE",
            ),
            notices(pending = listOf("android.permission.INTERNET"))!!.removed,
        )
        // Fallback rules alone would report the health split as removed even
        // when BODY_SENSORS is still requested.
        val fallbackOnly = AnalyzePermissionChangesUseCase()(
            entityToInstall = AppEntity.BaseEntity(
                packageName = "example.app", sharedUserId = null,
                data = DataEntity.FileEntity("base.apk"), versionCode = 2,
                versionName = "2", label = "Example", icon = null,
                targetSdk = "35", minSdk = "28",
                permissions = listOf("android.permission.BODY_SENSORS"),
            ),
            installedAppInfo = InstalledAppInfo(
                "example.app", null, "Example", 1, "1", null, 28, 35,
                permissions = listOf(
                    "android.permission.BODY_SENSORS",
                    "android.permission.health.READ_HEART_RATE",
                ),
            ),
            systemSdkInt = 36,
        )!!
        assertEquals(
            listOf("android.permission.health.READ_HEART_RATE"),
            fallbackOnly.removed,
        )
    }
}
