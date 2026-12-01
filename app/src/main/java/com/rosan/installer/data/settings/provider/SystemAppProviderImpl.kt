// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.data.settings.provider

import android.content.Context
import android.content.pm.ApplicationInfo
import com.rosan.installer.core.bitmask.hasFlag
import com.rosan.installer.domain.settings.model.app.InstalledAppTarget
import com.rosan.installer.domain.settings.provider.SystemAppProvider
import com.rosan.installer.util.pm.compatVersionCode
import com.rosan.installer.util.pm.getCompatInstalledPackages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SystemAppProviderImpl(private val context: Context) : SystemAppProvider {
    private val labelCache = AppLabelCache()
    private val labelCacheMutex = Mutex()

    override suspend fun getInstalledApps(): List<InstalledAppTarget> = withContext(Dispatchers.IO) {
        labelCacheMutex.withLock {
            labelCache.useConfiguration(context.resources.configuration.locales.toLanguageTags())
            val packageManager = context.packageManager
            val apps = packageManager.getCompatInstalledPackages(0).map {
                currentCoroutineContext().ensureActive()
                val appInfo = it.applicationInfo
                InstalledAppTarget(
                    packageName = it.packageName,
                    versionName = it.versionName,
                    versionCode = it.compatVersionCode,
                    firstInstallTime = it.firstInstallTime,
                    lastUpdateTime = it.lastUpdateTime,
                    isSystemApp = appInfo!!.flags.hasFlag(ApplicationInfo.FLAG_SYSTEM),
                    label = labelCache.getOrLoad(it.packageName, it.lastUpdateTime, appInfo.sourceDir) {
                        appInfo.loadLabel(packageManager).toString()
                    },
                )
            }
            labelCache.retain(apps.mapTo(HashSet()) { it.packageName })
            apps
        }
    }
}
