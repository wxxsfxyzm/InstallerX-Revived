// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.engine.model.permission

/**
 * Permissions a package adds or removes compared with the installed app.
 * [addedDangerous] is the subset of [added] with dangerous protection level.
 */
data class PermissionChanges(
    val added: List<String>,
    val removed: List<String>,
    val addedDangerous: List<String> = emptyList(),
)
