// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.core.device

import com.rosan.installer.BuildConfig

internal val vivoIslandScene = "superx_scene_installerx_" + BuildConfig.APPLICATION_ID.replace('.', '_')

internal inline fun isVivoIslandRom(readProperty: (String) -> String?): Boolean {
    val release = readProperty("ro.vivo.os.build.display.id")
    return release == "OriginOS 6" || release == "OriginOS 7"
}
