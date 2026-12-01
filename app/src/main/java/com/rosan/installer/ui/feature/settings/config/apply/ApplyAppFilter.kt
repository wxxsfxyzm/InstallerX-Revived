// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.config.apply

import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** An installed app with its search text computed once per load instead of on every keystroke. */
internal class ApplyAppIndexEntry(val app: ApplyViewApp) {
    val searchText: String = "${app.label.orEmpty()}\n${app.packageName}".lowercase(Locale.ROOT)
}

internal fun List<ApplyViewApp>.toApplyIndex(): List<ApplyAppIndexEntry> = map(::ApplyAppIndexEntry)

/**
 * Filter by system-app visibility and [query], then sort.
 *
 * Apps in [selectedPackages] come first when [selectedFirst] is on. Ties on [orderType] fall back to
 * the other order types so the result is deterministic, and [orderInReverse] reverses the whole order.
 */
internal suspend fun filterAndSortApps(
    index: List<ApplyAppIndexEntry>,
    selectedPackages: Set<String?>,
    query: String,
    showSystemApp: Boolean,
    orderType: ApplyViewState.OrderType,
    orderInReverse: Boolean,
    selectedFirst: Boolean,
): List<ApplyViewApp> {
    val term = query.lowercase(Locale.ROOT)
    val filtered = ArrayList<ApplyViewApp>(index.size)
    for (entry in index) {
        currentCoroutineContext().ensureActive()
        if ((showSystemApp || !entry.app.isSystemApp) && (term.isEmpty() || term in entry.searchText)) {
            filtered.add(entry.app)
        }
    }

    var comparator = orderComparator(orderType)
    ApplyViewState.OrderType.entries
        .filter { it != orderType }
        .forEach { comparator = comparator.then(orderComparator(it)) }
    if (selectedFirst) {
        comparator = compareBy<ApplyViewApp> { if (it.packageName in selectedPackages) 0 else 1 }.then(comparator)
    }
    if (orderInReverse) comparator = comparator.reversed()

    filtered.sortWith(comparator)
    return filtered
}

private fun orderComparator(type: ApplyViewState.OrderType): Comparator<ApplyViewApp> = when (type) {
    ApplyViewState.OrderType.Label -> compareBy { it.label.orEmpty() }
    ApplyViewState.OrderType.PackageName -> compareBy { it.packageName }
    ApplyViewState.OrderType.FirstInstallTime -> compareBy { it.firstInstallTime }
}
