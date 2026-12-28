// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.provider

import com.rosan.installer.domain.engine.model.permission.SplitPermissionRule

fun interface SplitPermissionRulesProvider {
    fun getRules(): List<SplitPermissionRule>
}
