// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.theme

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.core.view.WindowCompat
import com.rosan.installer.domain.settings.model.preferences.theme.PaletteStyle
import com.rosan.installer.domain.settings.model.preferences.theme.ThemeColorSpec
import com.rosan.installer.domain.settings.model.preferences.theme.ThemeMode
import com.rosan.installer.ui.theme.material.animateAsState
import com.rosan.installer.ui.theme.material.dynamicColorScheme
import com.itos.coui.theme.CouiTheme
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec as MiuixColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle as MiuixPaletteStyle

private val LocalUseMiuixOs4 = staticCompositionLocalOf { false }
private val LocalIsDark = staticCompositionLocalOf { false }
private val LocalPaletteStyle = staticCompositionLocalOf { PaletteStyle.Expressive }
private val LocalThemeColorSpec = staticCompositionLocalOf { ThemeColorSpec.SPEC_2025 }
private val LocalSeedColor = staticCompositionLocalOf { Color.Unspecified }
private val LocalThemeMode = staticCompositionLocalOf { ThemeMode.SYSTEM }
private val LocalUseMiuixMonet = staticCompositionLocalOf { false }
private val LocalUseDynamicColor = staticCompositionLocalOf { false }

val LocalInstallerColorScheme = staticCompositionLocalOf<ColorScheme> { error("No ColorScheme provided") }

object InstallerTheme {
    val useMiuixOs4: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalUseMiuixOs4.current

    val colorScheme: ColorScheme
        @Composable @ReadOnlyComposable
        get() = LocalInstallerColorScheme.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalIsDark.current

    val seedColor: Color
        @Composable @ReadOnlyComposable
        get() = LocalSeedColor.current

    val paletteStyle: PaletteStyle
        @Composable @ReadOnlyComposable
        get() = LocalPaletteStyle.current

    val colorSpec: ThemeColorSpec
        @Composable @ReadOnlyComposable
        get() = LocalThemeColorSpec.current

    val themeMode: ThemeMode
        @Composable @ReadOnlyComposable
        get() = LocalThemeMode.current

    val useMiuixMonet: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalUseMiuixMonet.current

    val useDynamicColor: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalUseDynamicColor.current
}

@Composable
fun InstallerTheme(
    useMiuix: Boolean,
    useCoui: Boolean = false,
    themeMode: ThemeMode,
    paletteStyle: PaletteStyle,
    colorSpec: ThemeColorSpec,
    useDynamicColor: Boolean,
    useMiuixMonet: Boolean,
    seedColor: Color,
    useAmoled: Boolean = false,
    useMiuixOs4: Boolean = false,
    couiTranslucentRoot: Boolean = false,
    content: @Composable () -> Unit,
) {
    val preservedContent = remember {
        movableContentOf<@Composable () -> Unit> { targetContent ->
            targetContent()
        }
    }

    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val keyColor = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        colorResource(id = android.R.color.system_accent1_500)
    } else {
        seedColor
    }

    // 1. Generate the base scheme with spec support
    val baseColorScheme = remember(keyColor, isDark, paletteStyle, colorSpec) {
        dynamicColorScheme(
            keyColor = keyColor,
            isDark = isDark,
            style = paletteStyle,
            colorSpec = colorSpec,
        )
    }

    // Only callers that opt in use AMOLED backgrounds, and only in dark mode.
    val colorScheme = if (useAmoled && isDark) {
        baseColorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color.Black,
        )
    } else {
        baseColorScheme
    }

    // 2. Wrap it with smooth transitions
    val animatedColorScheme = colorScheme.animateAsState()

    CompositionLocalProvider(
        LocalUseMiuixOs4 provides (
            useMiuix && useMiuixOs4 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRenderEffectSupported()
            ),
        LocalIsDark provides isDark,
        LocalPaletteStyle provides paletteStyle,
        LocalSeedColor provides seedColor,
        LocalInstallerColorScheme provides animatedColorScheme,
        LocalThemeMode provides themeMode,
        LocalUseMiuixMonet provides useMiuixMonet,
        LocalUseDynamicColor provides useDynamicColor,
        LocalThemeColorSpec provides colorSpec,
    ) {
        // Disable navigation bar contrast enforced for Android 10 and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            NavigationBarContrastHandler()
        }

        if (useCoui) {
            InstallerCouiTheme(
                darkTheme = isDark,
                colorScheme = animatedColorScheme,
                translucentRoot = couiTranslucentRoot,
            ) {
                preservedContent(content)
            }
        } else if (useMiuix) {
            InstallerMiuixTheme(
                darkTheme = isDark,
                themeMode = themeMode,
                useDynamicColor = useDynamicColor,
                useMiuixMonet = useMiuixMonet,
                seedColor = seedColor,
                paletteStyle = paletteStyle,
                colorSpec = colorSpec,
            ) {
                val colors = MiuixTheme.colorScheme
                // Keep the controller's dynamic-color mode and the card palette intact.
                MiuixTheme(
                    colors = if (useAmoled && isDark) colors.copy(surface = Color.Black) else colors,
                ) {
                    preservedContent(content)
                }
            }
        } else {
            InstallerMaterialExpressiveTheme(
                darkTheme = isDark,
                colorScheme = animatedColorScheme,
            ) {
                preservedContent(content)
            }
        }
    }
}
@Composable
fun InstallerCouiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorScheme: ColorScheme,
    compatStatusBarColor: Boolean = true,
    translucentRoot: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (compatStatusBarColor) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as ComponentActivity).window
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    // COUI 组件使用 CouiTheme 的颜色；同时保留 Material 主题，使 COUI 模式下复用的
    // 既有 Material 3 页面（设置子页等）仍能拿到正确配色，不出现默认紫色兜底。
    // 深色模式：COUI 预设的 card = 0x1AFFFFFF（10% 白）在纯黑上几乎不可见，
    // 导致“深色全是黑底、浅色白卡明显”的观感差异。这里给深色换成实心卡片色，
    // 与浅色模式的“白卡 + 浅灰底”保持同一层级关系。
    val baseScheme = if (darkTheme) {
        com.itos.coui.theme.CouiPresets.Dark
    } else {
        com.itos.coui.theme.CouiPresets.Light
    }
    // 安装页（translucentRoot）里卡片/容器也做半透明：
    // 否则弹窗绝大部分面积是实色卡片，面板再透也看不到背景。
    val couiScheme = baseScheme
    CouiTheme(darkTheme = darkTheme, colorScheme = couiScheme) {
        // ProvideCouiMenuBackdrop 是 COUI 官方的窗口采样源入口：
        // 它创建 "menu-window" backdrop 并提供 LocalCouiMenuBackdrop，
        // 菜单（CouiMenuMaterial）和弹窗（CouiDialogMaterial）都从这里取背景。
        // 自己用 rememberCouiBackdrop 拼只能满足弹窗，菜单材质会退回不透明。
        com.itos.coui.menu.ProvideCouiMenuBackdrop { rootModifier ->
            val rootBackdrop = com.itos.coui.menu.rememberCouiWindowBackdrop()
            // 根层必须有真实绘制的背景，否则弹窗/菜单的材质采样源为空，
            // 会降级成纯色（实测按钮变黑、菜单不磨砂）。这里画凝光渐变作为采样源。
            val couiColors = com.itos.coui.theme.CouiTheme.colorScheme
            // 安装页（translucentRoot = true）根层不铺任何底色：
            // 完全透明后，Activity 的跨窗口模糊（blurBehindRadius = 14）直接透出下层内容，
            // 弹窗再叠低 alpha 面板，才能真的「看出透」。
            // 其它页面照旧铺凝光渐变，避免露出窗口默认底色。
            val tint = couiColors.accent.copy(alpha = if (darkTheme) 0.16f else 0.08f)
            val rootModifierResolved = if (translucentRoot) {
                rootModifier.fillMaxSize()
            } else {
                rootModifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(couiColors.background, tint, couiColors.background),
                        ),
                    )
            }
            androidx.compose.foundation.layout.Box(
                rootModifierResolved,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.rosan.installer.ui.page.coui.widgets.LocalCouiRootBackdrop provides rootBackdrop,
                ) {
                    MaterialExpressiveTheme(
                        colorScheme = colorScheme,
                        motionScheme = MotionScheme.expressive(),
                        typography = Typography,
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun InstallerMaterialExpressiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorScheme: ColorScheme,
    compatStatusBarColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (compatStatusBarColor) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as ComponentActivity).window
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    // Applies Material 3 Expressive defaults including the expressive MotionScheme
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = Typography,
        content = content,
    )
}

@Composable
fun InstallerMiuixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: ThemeMode,
    useMiuixMonet: Boolean,
    useDynamicColor: Boolean = false,
    compatStatusBarColor: Boolean = true,
    seedColor: Color,
    paletteStyle: PaletteStyle,
    colorSpec: ThemeColorSpec,
    content: @Composable () -> Unit,
) {
    if (compatStatusBarColor) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as ComponentActivity).window
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    val controller = if (useMiuixMonet) {
        // --- Monet Engine Path ---
        val keyColor = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            colorResource(id = android.R.color.system_accent1_500)
        } else {
            seedColor
        }

        val colorSchemeMode = when (themeMode) {
            ThemeMode.SYSTEM -> ColorSchemeMode.MonetSystem
            ThemeMode.LIGHT -> ColorSchemeMode.MonetLight
            ThemeMode.DARK -> ColorSchemeMode.MonetDark
        }

        val style = when (paletteStyle) {
            PaletteStyle.TonalSpot -> MiuixPaletteStyle.TonalSpot
            PaletteStyle.Neutral -> MiuixPaletteStyle.Neutral
            PaletteStyle.Vibrant -> MiuixPaletteStyle.Vibrant
            PaletteStyle.Expressive -> MiuixPaletteStyle.Expressive
            PaletteStyle.Rainbow -> MiuixPaletteStyle.Rainbow
            PaletteStyle.FruitSalad -> MiuixPaletteStyle.FruitSalad
            PaletteStyle.Monochrome -> MiuixPaletteStyle.Monochrome
            PaletteStyle.Fidelity -> MiuixPaletteStyle.Fidelity
            PaletteStyle.Content -> MiuixPaletteStyle.Content
            PaletteStyle.Cmf -> MiuixPaletteStyle.Cmf
        }

        // Pass the saved preference; Miuix resolves palette support and forces SPEC_2026 for Cmf.
        // SPEC_2026 is only an effective spec in our UI, so fall back to the default preference.
        val preferredColorSpec = when (colorSpec) {
            ThemeColorSpec.SPEC_2021 -> MiuixColorSpec.Spec2021
            else -> MiuixColorSpec.Spec2025
        }

        remember(colorSchemeMode, keyColor, paletteStyle, preferredColorSpec, darkTheme) {
            ThemeController(
                colorSchemeMode = colorSchemeMode,
                keyColor = keyColor,
                paletteStyle = style,
                colorSpec = preferredColorSpec,
                isDark = darkTheme,
            )
        }
    } else {
        // --- Default Miuix Theme Path ---
        val colorSchemeMode = when (themeMode) {
            ThemeMode.SYSTEM -> ColorSchemeMode.System
            ThemeMode.LIGHT -> ColorSchemeMode.Light
            ThemeMode.DARK -> ColorSchemeMode.Dark
        }

        remember(colorSchemeMode, darkTheme) {
            ThemeController(
                colorSchemeMode = colorSchemeMode,
                isDark = darkTheme,
            )
        }
    }

    MiuixTheme(
        controller = controller,
        content = content,
    )
}

@RequiresApi(Build.VERSION_CODES.Q)
@Composable
private fun NavigationBarContrastHandler() {
    val configuration = LocalConfiguration.current
    val activity = LocalActivity.current

    DisposableEffect(configuration) {
        val window = activity?.window
        window?.isNavigationBarContrastEnforced = false

        onDispose { /** Keep empty as we want this behavior to persist **/ }
    }
}
