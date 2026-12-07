// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.activity

import android.app.Activity
import androidx.compose.ui.platform.LocalView
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.preferences.ThemeState
import com.rosan.installer.domain.settings.provider.ThemeStateProvider
import com.rosan.installer.ui.page.main.installer.InstallerPage
import com.rosan.installer.ui.page.coui.installer.CouiInstallerPage
import com.rosan.installer.ui.page.miuix.installer.MiuixInstallerPage
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.isPhoneDevice
import com.rosan.installer.ui.util.requestPortraitOrientationOnPhoneSafely
import org.koin.compose.koinInject

@Composable
fun InstallerActivityContent(session: InstallerSessionRepository, themeStateProvider: ThemeStateProvider = koinInject()) {
    val uiState by themeStateProvider.themeStateFlow.collectAsState(initial = ThemeState())
    if (!uiState.isLoaded) return

    val context = LocalContext.current
    val isPhone = context.isPhoneDevice
    LaunchedEffect(context, isPhone) {
        (context as? Activity)?.requestPortraitOrientationOnPhoneSafely(isPhone)
    }

    // 系统背后模糊：窗口背景必须是「半透明底色」而不是全透明，
    // 否则系统拿不到可模糊的底，会直接渲染成一块纯黑（实测黑屏）。
    // 这里给窗口铺一层很淡的压暗色，再开 FLAG_BLUR_BEHIND，两者配合才出磨砂底。
    val windowBlurWanted = uiState.useCoui && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    LaunchedEffect(windowBlurWanted) {
        val activity = context as? Activity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        val window = activity.window
        val lp = window.attributes
        if (windowBlurWanted && activity.windowManager.isCrossWindowBlurEnabled) {
            window.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(0x40000000),
            )
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.setBackgroundBlurRadius(14)
            lp.blurBehindRadius = 14
            window.attributes = lp
        } else {
            window.setBackgroundBlurRadius(0)
            lp.blurBehindRadius = 0
            window.attributes = lp
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }

    InstallerTheme(
        useMiuix = uiState.useMiuix,
        useCoui = uiState.useCoui,
        useMiuixOs4 = false, // Do not use OS4 style in installation
        couiTranslucentRoot = true, // 安装页半透明窗口：让系统跨窗口模糊透上来
        themeMode = uiState.themeMode,
        paletteStyle = uiState.paletteStyle,
        colorSpec = uiState.colorSpec,
        useDynamicColor = uiState.useDynamicColor,
        useMiuixMonet = uiState.useMiuixMonet,
        seedColor = androidx.compose.ui.graphics.Color(uiState.seedColor),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (uiState.useCoui) {
                CouiInstallerPage(session)
            } else if (uiState.useMiuix) {
                MiuixInstallerPage(session)
            } else {
                InstallerPage(session)
            }
        }
    }
}
