// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.installer

import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.packageinfo.PackageAnalysisResult
import com.rosan.installer.domain.session.model.SelectInstallEntity

/** Whether the app of a package is selected. Splits only count when there is no base to install. */
internal fun List<SelectInstallEntity>.isAppSelected(): Boolean {
    val bases = filter { it.app is AppEntity.BaseEntity }
    return bases.ifEmpty { filter { it.app !is AppEntity.ModuleEntity } }.any { it.selected }
}

/**
 * Whether every app in a batch is selected, or null when there are fewer than two apps and selecting all of
 * them is pointless. Modules are ignored, because they cannot be installed together with apps.
 */
internal fun List<PackageAnalysisResult>.areAllAppsSelected(): Boolean? = filter { result -> result.appEntities.any { it.app !is AppEntity.ModuleEntity } }
    .takeIf { it.size > 1 }
    ?.all { it.appEntities.isAppSelected() }
