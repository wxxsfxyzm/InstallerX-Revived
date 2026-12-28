// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.permission

import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule
import com.rosan.installer.domain.engine.provider.SplitPermissionRulesProvider

/**
 * Split-permission rules used below Android 10 and whenever the platform
 * PermissionManager API is unavailable. Mirrors the unconditional AOSP
 * platform.xml entries validated by CTS SplitPermissionsSystemTest,
 * including Bluetooth legacy translation in both directions below target 31
 * and READ_PRIVILEGED_PHONE_STATE -> READ_PHONE_STATE. Feature-flagged
 * health splits such as BODY_SENSORS -> health.READ_HEART_RATE stay out of
 * this table; those come from the device on Android 10+.
 */
object FallbackSplitPermissionRules : SplitPermissionRulesProvider {
    val fallbackRules: List<SplitPermissionRule> = listOf(
        SplitPermissionRule(
            "android.permission.ACCESS_FINE_LOCATION",
            null,
            listOf("android.permission.ACCESS_COARSE_LOCATION"),
        ),
        SplitPermissionRule(
            "android.permission.WRITE_EXTERNAL_STORAGE",
            null,
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
        ),
        SplitPermissionRule(
            "android.permission.READ_PRIVILEGED_PHONE_STATE",
            null,
            listOf("android.permission.READ_PHONE_STATE"),
        ),
        SplitPermissionRule(
            "android.permission.READ_CONTACTS",
            16,
            listOf("android.permission.READ_CALL_LOG"),
            introducedInSdk = 16,
        ),
        SplitPermissionRule(
            "android.permission.WRITE_CONTACTS",
            16,
            listOf("android.permission.WRITE_CALL_LOG"),
            introducedInSdk = 16,
        ),
        SplitPermissionRule(
            "android.permission.ACCESS_FINE_LOCATION",
            29,
            listOf("android.permission.ACCESS_BACKGROUND_LOCATION"),
            introducedInSdk = 29,
        ),
        SplitPermissionRule(
            "android.permission.ACCESS_COARSE_LOCATION",
            29,
            listOf("android.permission.ACCESS_BACKGROUND_LOCATION"),
            introducedInSdk = 29,
        ),
        SplitPermissionRule(
            "android.permission.READ_EXTERNAL_STORAGE",
            29,
            listOf("android.permission.ACCESS_MEDIA_LOCATION"),
            introducedInSdk = 29,
        ),
        SplitPermissionRule(
            "android.permission.WRITE_EXTERNAL_STORAGE",
            29,
            listOf("android.permission.ACCESS_MEDIA_LOCATION"),
            introducedInSdk = 29,
        ),
        SplitPermissionRule(
            "android.permission.BLUETOOTH",
            31,
            listOf(
                "android.permission.BLUETOOTH_SCAN",
                "android.permission.BLUETOOTH_CONNECT",
                "android.permission.BLUETOOTH_ADVERTISE",
            ),
            introducedInSdk = 31,
        ),
        SplitPermissionRule(
            "android.permission.BLUETOOTH_ADMIN",
            31,
            listOf(
                "android.permission.BLUETOOTH_SCAN",
                "android.permission.BLUETOOTH_CONNECT",
                "android.permission.BLUETOOTH_ADVERTISE",
            ),
            introducedInSdk = 31,
        ),
        SplitPermissionRule(
            "android.permission.BLUETOOTH_CONNECT",
            31,
            listOf(
                "android.permission.BLUETOOTH",
                "android.permission.BLUETOOTH_ADMIN",
            ),
            introducedInSdk = 31,
        ),
        SplitPermissionRule(
            "android.permission.BLUETOOTH_SCAN",
            31,
            listOf(
                "android.permission.BLUETOOTH",
                "android.permission.BLUETOOTH_ADMIN",
            ),
            introducedInSdk = 31,
        ),
        SplitPermissionRule(
            "android.permission.BODY_SENSORS",
            33,
            listOf("android.permission.BODY_SENSORS_BACKGROUND"),
            introducedInSdk = 33,
        ),
        SplitPermissionRule(
            "android.permission.READ_EXTERNAL_STORAGE",
            33,
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO",
            ),
            introducedInSdk = 33,
        ),
        SplitPermissionRule(
            "android.permission.WRITE_EXTERNAL_STORAGE",
            33,
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO",
            ),
            introducedInSdk = 33,
        ),
        SplitPermissionRule(
            "android.permission.ACCESS_MEDIA_LOCATION",
            null,
            listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            introducedInSdk = 34,
        ),
        SplitPermissionRule(
            "android.permission.READ_MEDIA_IMAGES",
            null,
            listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            introducedInSdk = 34,
        ),
        SplitPermissionRule(
            "android.permission.READ_MEDIA_VIDEO",
            null,
            listOf("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"),
            introducedInSdk = 34,
        ),
    )

    override fun getRules(): List<SplitPermissionRule> = fallbackRules
}
