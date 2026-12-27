// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.model.permission

/**
 * One platform split-permission rule: requesting [source] also implies
 * [generated] while the app's target SDK is below [splitTargetSdk].
 * A null [splitTargetSdk] means the split has no target limit.
 * [introducedInSdk] is used by the fallback table on older devices.
 */
data class SplitPermissionRule(
    val source: String,
    val splitTargetSdk: Int?,
    val generated: List<String>,
    val introducedInSdk: Int = 1,
)
