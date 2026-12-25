package com.rosan.installer.domain.engine.model.packageinfo

import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import com.rosan.installer.core.device.model.Architecture

data class InstalledAppInfo(
    val packageName: String,
    val icon: Drawable?,
    val label: String,
    val versionCode: Long,
    val versionName: String,
    val applicationInfo: ApplicationInfo?,
    val minSdk: Int?,
    val targetSdk: Int?,
    val signatureHash: String? = null,
    val signatureInfo: AppSignatureInfo? = null,
    val isSystemApp: Boolean = false,
    val isUninstalled: Boolean = false,
    val isArchived: Boolean = false,
    val packageSize: Long = 0L,
    val sourceDir: String? = null,
    val architecture: Architecture? = null,
    val permissions: List<String> = emptyList(),
    // Subset of permissions the platform added implicitly (split rules),
    // from PackageInfo.REQUESTED_PERMISSION_IMPLICIT where available
    val implicitPermissions: List<String> = emptyList(),
)
