// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.feature.settings.config.apply

import java.text.CollationKey
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** An installed app with its search text and label sort key computed once per load instead of on every keystroke. */
internal class ApplyAppIndexEntry(val app: ApplyViewApp) {
    val searchText: String = "${app.label.orEmpty()}\n${app.packageName}".lowercase(Locale.ROOT)
    val labelKey: CollationKey = LabelCollation.key(app.label.orEmpty())
}

/**
 * Compares labels so Chinese sorts by pinyin and Latin letters alphabetically, ignoring case.
 *
 * The order between scripts comes from the platform: Android's ICU collation places Chinese labels
 * before Latin ones, while the JVM places Latin first. Keys come from one collator so every load
 * compares with the same rules.
 */
internal object LabelCollation {
    private val collator = Collator.getInstance(Locale.SIMPLIFIED_CHINESE).apply {
        strength = Collator.SECONDARY
        decomposition = Collator.CANONICAL_DECOMPOSITION
    }

    fun key(label: String): CollationKey = synchronized(collator) { collator.getCollationKey(label) }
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
    val filtered = ArrayList<ApplyAppIndexEntry>(index.size)
    for (entry in index) {
        currentCoroutineContext().ensureActive()
        if ((showSystemApp || !entry.app.isSystemApp) && (term.isEmpty() || term in entry.searchText)) {
            filtered.add(entry)
        }
    }

    var comparator = orderComparator(orderType)
    ApplyViewState.OrderType.entries
        .filter { it != orderType }
        .forEach { comparator = comparator.then(orderComparator(it)) }
    if (selectedFirst) {
        comparator = compareBy<ApplyAppIndexEntry> { if (it.app.packageName in selectedPackages) 0 else 1 }.then(comparator)
    }
    if (orderInReverse) comparator = comparator.reversed()

    filtered.sortWith(comparator)
    return filtered.map { it.app }
}

private fun orderComparator(type: ApplyViewState.OrderType): Comparator<ApplyAppIndexEntry> = when (type) {
    ApplyViewState.OrderType.Label -> compareBy { it.labelKey }
    ApplyViewState.OrderType.PackageName -> compareBy { it.app.packageName }
    ApplyViewState.OrderType.FirstInstallTime -> compareBy { it.app.firstInstallTime }
}
