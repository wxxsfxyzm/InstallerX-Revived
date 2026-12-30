// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.domain.session.model

import com.rosan.installer.domain.engine.model.packageinfo.AppEntity

/**
 * @property recommended Whether to install this file when its package gets selected. Unlike [selected] it
 *   does not change with the choices of the user.
 */
data class SelectInstallEntity(
    val app: AppEntity,
    val selected: Boolean,
    val recommended: Boolean = selected,
)
