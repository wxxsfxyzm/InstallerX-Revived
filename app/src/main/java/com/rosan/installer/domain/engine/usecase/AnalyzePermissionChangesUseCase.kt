// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.usecase

import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.InstalledAppInfo
import com.rosan.installer.domain.engine.model.permission.PermissionChanges
import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule
import com.rosan.installer.domain.engine.permission.FallbackSplitPermissionRules
import com.rosan.installer.domain.engine.provider.SplitPermissionRulesProvider

class AnalyzePermissionChangesUseCase(
    private val splitPermissionRulesProvider: SplitPermissionRulesProvider = FallbackSplitPermissionRules,
) {
    /**
     * Compares the permissions of [entityToInstall] with the installed app.
     * Returns null when nothing changed or when no diff can be claimed: there is
     * no active installed app, or the pending manifest was not parsed (for
     * example a bundle base taken from container metadata).
     */
    operator fun invoke(
        entityToInstall: AppEntity.BaseEntity?,
        installedAppInfo: InstalledAppInfo?,
        systemSdkInt: Int,
        dangerousPermissions: Set<String> = emptySet(),
    ): PermissionChanges? {
        val pending = entityToInstall?.permissions?.toSet() ?: return null
        if (installedAppInfo == null || installedAppInfo.isUninstalled || installedAppInfo.isArchived) return null

        val installed = installedAppInfo.permissions.toSet()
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
        val removed = (installed - pending - implicit).sorted()
        if (added.isEmpty() && removed.isEmpty()) return null

        return PermissionChanges(
            added = added,
            removed = removed,
            addedDangerous = added.filter {
                it in dangerousPermissions || it in entityToInstall.declaredDangerousPermissions
            },
        )
    }

    // Split permissions are only implicit while the pending manifest still
    // requests the source permission they were split from. If the source is
    // gone too, the split permission really is being removed and must be
    // reported. Rules come from the device on Android 10+ and from the
    // fallback table otherwise. Applied transitively, so for example
    // WRITE_EXTERNAL_STORAGE also implies the READ_MEDIA_* splits.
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
        val splitPermissions = splitPermissionRulesProvider.getRules()
        var changed = true
        while (changed) {
            changed = false
            val sources = pending + implicit
            for (rule in splitPermissions) {
                if (rule.appliesTo(sources, effectiveTargetSdk, systemSdkInt) &&
                    implicit.addAll(rule.generated)
                ) {
                    changed = true
                }
            }
        }
        return implicit
    }

    private fun SplitPermissionRule.appliesTo(
        sources: Set<String>,
        effectiveTargetSdk: Int,
        systemSdkInt: Int,
    ): Boolean = source in sources &&
        systemSdkInt >= introducedInSdk &&
        (splitTargetSdk == null || effectiveTargetSdk < splitTargetSdk)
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
