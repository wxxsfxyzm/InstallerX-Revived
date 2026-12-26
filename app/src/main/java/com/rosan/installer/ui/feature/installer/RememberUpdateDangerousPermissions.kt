// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.InstalledAppInfo
import com.rosan.installer.domain.engine.usecase.permissionsNeedingDangerousClassification
import com.rosan.installer.util.pm.dangerousPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves dangerous protection levels only for permissions an active update
 * adds, and does the PackageManager lookups off the main thread.
 */
@Composable
fun rememberUpdateDangerousPermissions(
    context: Context,
    entityToInstall: AppEntity.BaseEntity?,
    installedAppInfo: InstalledAppInfo?,
): Set<String> {
    val permissions = remember(entityToInstall?.permissions, installedAppInfo) {
        permissionsNeedingDangerousClassification(
            entityToInstall,
            installedAppInfo,
        )
    }
    val dangerousPermissions by produceState(emptySet<String>(), context, permissions) {
        value = if (permissions.isEmpty()) {
            emptySet()
        } else {
            withContext(Dispatchers.IO) {
                context.dangerousPermissions(permissions)
            }
        }
    }
    return dangerousPermissions
}
