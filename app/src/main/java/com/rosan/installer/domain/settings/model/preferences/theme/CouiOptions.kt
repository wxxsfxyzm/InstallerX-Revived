// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.domain.settings.model.preferences.theme

/**
 * Options that only apply to the COUI UI family.
 *
 * @property useMonet Whether COUI uses the shared Material color scheme instead of its preset palette.
 * @property useContourGlow Whether floating controls draw the ColorOS luminous contour.
 * @property dialogBlurRadius Background blur radius of the floating installer dialog, in [BLUR_RADIUS_RANGE].
 * @property dialogGlassOpacity Surface opacity percentage of the floating installer dialog, in [GLASS_OPACITY_RANGE].
 */
data class CouiOptions(
    val useMonet: Boolean = false,
    val useContourGlow: Boolean = true,
    val dialogBlurRadius: Int = DEFAULT_BLUR_RADIUS,
    val dialogGlassOpacity: Int = DEFAULT_GLASS_OPACITY,
) {
    companion object {
        const val DEFAULT_BLUR_RADIUS = 120
        const val DEFAULT_GLASS_OPACITY = 88
        val BLUR_RADIUS_RANGE = 0..200
        val GLASS_OPACITY_RANGE = 40..100
    }
}
