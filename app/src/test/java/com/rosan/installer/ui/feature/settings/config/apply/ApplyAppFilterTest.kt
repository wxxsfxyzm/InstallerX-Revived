// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.config.apply

import com.rosan.installer.ui.feature.settings.config.apply.ApplyViewState.OrderType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class ApplyAppFilterTest {
    private fun app(packageName: String, label: String?, installed: Long = 0L, system: Boolean = false) = ApplyViewApp(
        packageName = packageName,
        versionName = null,
        versionCode = 0L,
        firstInstallTime = installed,
        lastUpdateTime = 0L,
        isSystemApp = system,
        label = label,
    )

    private val apps = listOf(
        app("com.example.beta", "Beta", installed = 3),
        app("com.example.alpha", "Alpha", installed = 2),
        app("com.android.system", "System", installed = 1, system = true),
        app("org.nolabel", null, installed = 4),
    )

    private suspend fun result(
        query: String = "",
        showSystemApp: Boolean = false,
        orderType: OrderType = OrderType.Label,
        orderInReverse: Boolean = false,
        selectedFirst: Boolean = false,
        selected: Set<String?> = emptySet(),
    ) = filterAndSortApps(apps.toApplyIndex(), selected, query, showSystemApp, orderType, orderInReverse, selectedFirst)
        .map { it.packageName }

    @Test
    fun `system apps are hidden unless enabled`() = runTest {
        assertEquals(false, "com.android.system" in result())
        assertEquals(true, "com.android.system" in result(showSystemApp = true))
    }

    @Test
    fun `query matches label or package name ignoring case`() = runTest {
        assertEquals(listOf("com.example.alpha"), result(query = "ALPHA"))
        assertEquals(listOf("com.example.alpha", "com.example.beta"), result(query = "com.example"))
        assertEquals(listOf("org.nolabel"), result(query = "nolabel"))
    }

    @Test
    fun `missing labels sort as empty text`() = runTest {
        assertEquals(listOf("org.nolabel", "com.example.alpha", "com.example.beta"), result())
    }

    @Test
    fun `orders by the selected type and reverses`() = runTest {
        assertEquals(listOf("com.example.alpha", "com.example.beta", "org.nolabel"), result(orderType = OrderType.FirstInstallTime))
        assertEquals(
            listOf("org.nolabel", "com.example.beta", "com.example.alpha"),
            result(orderType = OrderType.FirstInstallTime, orderInReverse = true),
        )
    }

    @Test
    fun `selected apps come first and reversing also reverses that group`() = runTest {
        val selected = setOf<String?>("com.example.beta")
        assertEquals(
            listOf("com.example.beta", "org.nolabel", "com.example.alpha"),
            result(selectedFirst = true, selected = selected),
        )
        assertEquals(
            listOf("com.example.alpha", "org.nolabel", "com.example.beta"),
            result(selectedFirst = true, selected = selected, orderInReverse = true),
        )
    }

    @Test
    fun `labels sort Latin alphabetically ignoring case, then Chinese by pinyin`() = runTest {
        val mixed = listOf(
            app("t", "腾讯"),
            app("z", "zebra"),
            app("b", "百度"),
            app("B", "Bilibili"),
            app("a", "alipay"),
            app("y", "阿里"),
        ).toApplyIndex()
        val sorted = filterAndSortApps(mixed, emptySet(), "", false, OrderType.Label, false, false)
        // Chinese collation places Latin before Han: alipay, Bilibili, zebra, 阿 (a), 百 (bai), 腾 (teng)
        assertEquals(listOf("a", "B", "z", "y", "b", "t"), sorted.map { it.packageName })
    }

    @Test
    fun `ties fall back to the other order types`() = runTest {
        val twins = listOf(app("b.pkg", "Same", installed = 1), app("a.pkg", "Same", installed = 2)).toApplyIndex()
        val sorted = filterAndSortApps(twins, emptySet(), "", false, OrderType.Label, false, false)
        assertEquals(listOf("a.pkg", "b.pkg"), sorted.map { it.packageName })
    }
}
