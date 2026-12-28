// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.engine.model.permission.PermissionChanges
import com.rosan.installer.domain.engine.usecase.AnalyzePermissionChangesUseCase
import com.rosan.installer.domain.engine.usecase.permissionsNeedingDangerousClassification
import com.rosan.installer.util.pm.dangerousPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Permission changes of the selected base package compared with the installed app.
 * Dangerous protection levels are resolved off the main thread, and only for
 * permissions an active update adds.
 */
@Composable
fun rememberPermissionChanges(currentPackage: PackageAnalysisResult?): PermissionChanges? {
    val context = LocalContext.current
    val analyzePermissionChanges = koinInject<AnalyzePermissionChangesUseCase>()
    val installedAppInfo = currentPackage?.installedAppInfo
    val entityToInstall = remember(currentPackage) {
        currentPackage?.appEntities
            ?.filter { it.selected }
            ?.firstNotNullOfOrNull { it.app as? AppEntity.BaseEntity }
    }
    val permissions = remember(entityToInstall, installedAppInfo) {
        permissionsNeedingDangerousClassification(entityToInstall, installedAppInfo)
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
    return remember(entityToInstall, installedAppInfo, dangerousPermissions) {
        analyzePermissionChanges(
            entityToInstall = entityToInstall,
            installedAppInfo = installedAppInfo,
            systemSdkInt = Build.VERSION.SDK_INT,
            dangerousPermissions = dangerousPermissions,
        )
    }
}

/** Description of the permission list entry: the change counts, or the default text without changes. */
@Composable
fun permissionListDescription(changes: PermissionChanges?): String {
    val added = changes?.added?.size ?: 0
    val removed = changes?.removed?.size ?: 0
    return when {
        added > 0 && removed > 0 -> stringResource(R.string.permission_list_changed, added, removed)
        added > 0 -> stringResource(R.string.permission_list_added, added)
        removed > 0 -> stringResource(R.string.permission_list_removed, removed)
        else -> stringResource(R.string.permission_list_desc)
    }
}

/** Description of one permission, prefixed with how it changes in this update. */
@Composable
fun permissionDescription(permission: String, changes: PermissionChanges?): String {
    val change = when {
        changes == null -> null
        permission in changes.addedDangerous -> stringResource(R.string.permission_added_dangerous)
        permission in changes.added -> stringResource(R.string.permission_added)
        permission in changes.removed -> stringResource(R.string.permission_removed)
        else -> null
    }
    return if (change == null) permission else "$change · $permission"
}

/** Lists changed permissions first, including removed ones the pending package no longer requests. */
fun permissionsWithChanges(permissions: List<String>, changes: PermissionChanges?): List<String> {
    if (changes == null) return permissions.sorted()
    return (changes.added + changes.removed + permissions.sorted()).distinct()
}
