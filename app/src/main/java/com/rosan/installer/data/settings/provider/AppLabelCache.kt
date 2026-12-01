// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.settings.provider

/**
 * Remembers application labels between installed-app queries.
 *
 * Loading a label opens the app's resources, which dominates the cost of listing installed apps.
 * A cached label is reused while the package keeps the same update time and APK path, and the whole
 * cache is dropped when the label configuration (such as the locale) changes.
 *
 * Not thread-safe; callers serialize access.
 */
internal class AppLabelCache {
    private data class Entry(val lastUpdateTime: Long, val sourceDir: String?, val label: String)

    private val entries = HashMap<String, Entry>()
    private var configuration: String? = null

    /** Clears the cache when [configuration] differs from the one the labels were loaded with. */
    fun useConfiguration(configuration: String) {
        if (this.configuration != configuration) {
            entries.clear()
            this.configuration = configuration
        }
    }

    /** Returns the cached label for this package version, or the result of [load]. */
    fun getOrLoad(packageName: String, lastUpdateTime: Long, sourceDir: String?, load: () -> String): String {
        val cached = entries[packageName]
        if (cached != null && cached.lastUpdateTime == lastUpdateTime && cached.sourceDir == sourceDir) {
            return cached.label
        }
        return load().also { entries[packageName] = Entry(lastUpdateTime, sourceDir, it) }
    }

    /** Drops labels of packages that are no longer installed. */
    fun retain(packageNames: Set<String>) {
        entries.keys.retainAll(packageNames)
    }
}
