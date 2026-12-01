// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.data.settings.provider

import kotlin.test.Test
import kotlin.test.assertEquals

class AppLabelCacheTest {
    private var loads = 0

    private fun AppLabelCache.label(packageName: String, updated: Long = 1L, source: String = "/a.apk", label: String = packageName) = getOrLoad(packageName, updated, source) {
        loads++
        label
    }

    @Test
    fun `same package version reuses the label`() {
        val cache = AppLabelCache().apply { useConfiguration("en") }

        cache.label("app", label = "App")
        assertEquals("App", cache.label("app", label = "Other"))
        assertEquals(1, loads)
    }

    @Test
    fun `update time or APK path change reloads the label`() {
        val cache = AppLabelCache().apply { useConfiguration("en") }
        cache.label("app")

        cache.label("app", updated = 2L)
        cache.label("app", updated = 2L, source = "/b.apk")
        assertEquals(3, loads)
    }

    @Test
    fun `configuration change clears every label`() {
        val cache = AppLabelCache().apply { useConfiguration("en") }
        cache.label("app")

        cache.useConfiguration("en")
        cache.label("app")
        assertEquals(1, loads)

        cache.useConfiguration("zh-CN")
        cache.label("app")
        assertEquals(2, loads)
    }

    @Test
    fun `removed packages are dropped`() {
        val cache = AppLabelCache().apply { useConfiguration("en") }
        cache.label("kept")
        cache.label("removed")

        cache.retain(setOf("kept"))
        cache.label("kept")
        cache.label("removed")
        assertEquals(3, loads)
    }
}
