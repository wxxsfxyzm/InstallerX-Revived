// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.coui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.theme.CouiColorScheme
import com.itos.coui.theme.CouiPresets
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiDarkTheme

/**
 * Apply the COUI theme inside a Material theme.
 *
 * @param useMonet Whether COUI follows the surrounding Material color scheme. When off, COUI uses its preset palette.
 * @param useAmoledSurface Whether the preset dark palette uses a pure black background.
 * @param useContourGlow Whether floating controls draw the ColorOS luminous contour.
 */
@Composable
fun CouiInstallerTheme(
    isDark: Boolean,
    useMonet: Boolean,
    useAmoledSurface: Boolean = false,
    useContourGlow: Boolean = true,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalCouiDarkTheme provides isDark,
        LocalCouiContourGlowEnabled provides useContourGlow,
    ) {
        if (useMonet) {
            content()
        } else {
            CouiTheme(darkTheme = isDark, colorScheme = couiPresetColors(isDark, useAmoledSurface), content = content)
        }
    }
}

/** The COUI preset palette, with a pure black background when [useAmoledSurface] is on in dark mode. */
fun couiPresetColors(isDark: Boolean, useAmoledSurface: Boolean): CouiColorScheme = when {
    !isDark -> CouiPresets.Light
    useAmoledSurface -> CouiPresets.Dark.copy(background = Color.Black, surface = Color(0xFF141414))
    else -> CouiPresets.Dark
}
