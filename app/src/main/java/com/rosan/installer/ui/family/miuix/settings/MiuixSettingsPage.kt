// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rosan.installer.R
import com.rosan.installer.ui.family.miuix.settings.config.all.MiuixAllPage
import com.rosan.installer.ui.family.miuix.settings.history.MiuixHistoryPage
import com.rosan.installer.ui.family.miuix.settings.home.MiuixHomePage
import com.rosan.installer.ui.family.miuix.settings.preferred.MiuixPreferredPage
import com.rosan.installer.ui.miuix.widgets.LocalMiuixPageStartOverlay
import com.rosan.installer.ui.miuix.widgets.LocalMiuixTopAppBarTitleAlpha
import com.rosan.installer.ui.miuix.widgets.MiuixGlassNavigationAction
import com.rosan.installer.ui.miuix.widgets.MiuixGlassNavigationBar
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.MainPagerState
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.theme.InstallerTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.LayerBackdrop as MiuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Reusable Floating Bottom Bar
 */
@Composable
private fun SettingsFloatingBottomBar(
    mainPagerState: MainPagerState,
    navigationItems: List<NavigationItem>,
    glassBackdrop: MiuixLayerBackdrop?,
) {
    val navigator = LocalNavigator.current
    Box(
        modifier = Modifier.fillMaxWidth(),
    ) {
        val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
        val bottomMargin = maxOf(
            24.dp,
            WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues().calculateBottomPadding() + 8.dp,
        )
        MiuixGlassNavigationBar(
            items = navigationItems,
            selectedIndex = mainPagerState.selectedPage,
            onSelect = { mainPagerState.animateToPage(it) },
            backdrop = glassBackdrop,
            isDark = InstallerTheme.isDark,
            trailingAction = if (mainPagerState.selectedPage == 1) {
                {
                    MiuixGlassNavigationAction(
                        onClick = { navigator.push(Route.EditConfig(-1)) },
                        backdrop = glassBackdrop,
                        isDark = InstallerTheme.isDark,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                            contentDescription = stringResource(R.string.add),
                            modifier = Modifier.size(24.dp),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                null
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontalSafeInsets)
                .padding(start = 24.dp, end = 24.dp, bottom = bottomMargin),
        )
    }
}

/**
 * Compact Screen Layout (Portrait/Phone)
 */
@Composable
fun SettingsCompactLayout(
    configCount: Int,
    mainPagerState: MainPagerState,
    navigationItems: List<NavigationItem>,
    snackbarHostState: SnackbarHostState,
    glassBackdrop: MiuixLayerBackdrop?,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            SettingsFloatingBottomBar(
                mainPagerState = mainPagerState,
                navigationItems = navigationItems,
                glassBackdrop = glassBackdrop,
            )
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
    ) { paddingValues ->
        SettingsPagerContent(
            configCount = configCount,
            mainPagerState = mainPagerState,
            navigationItems = navigationItems,
            snackbarHostState = snackbarHostState,
            modifier = Modifier.fillMaxSize(),
            outerPadding = paddingValues,
            glassBackdrop = glassBackdrop,
        )
    }
}

/**
 * Wide Screen Layout (Tablet/Landscape): a floating glass rail overlays the pager's start edge. Expanded, the pager
 * makes room for the panel; collapsed, the rail becomes a capsule over the top bar title.
 */
@Composable
fun SettingsWideScreenLayout(
    configCount: Int,
    mainPagerState: MainPagerState,
    navigationItems: List<NavigationItem>,
    snackbarHostState: SnackbarHostState,
    glassBackdrop: MiuixLayerBackdrop?,
) {
    val navigator = LocalNavigator.current
    val expandRail = shouldExpandNavigationRail()
    val railState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) { railState.expanded = expandRail }
    val glassItems = remember(navigationItems) {
        navigationItems.map { GlassNavigationItem(icon = it.icon, label = it.label) }
    }
    val titleAlpha: () -> Float = remember(railState) { { railState.progress } }
    val pageStartOverlay: () -> Dp = remember(railState) {
        { (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * railState.progress }
    }
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

    Box(modifier = Modifier.fillMaxSize()) {
        // The pager stays full width so content scrolls under the rail; pages reserve its space as a start inset.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (glassBackdrop != null) Modifier.miuixLayerBackdrop(glassBackdrop) else Modifier)
                .background(MiuixTheme.colorScheme.surface),
        ) {
            CompositionLocalProvider(
                LocalMiuixTopAppBarTitleAlpha provides titleAlpha,
                LocalMiuixPageStartOverlay provides pageStartOverlay,
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = safeInsets,
                    snackbarHost = { SnackbarHost(state = snackbarHostState) },
                ) { paddingValues ->
                    SettingsPagerContent(
                        configCount = configCount,
                        mainPagerState = mainPagerState,
                        navigationItems = navigationItems,
                        snackbarHostState = snackbarHostState,
                        modifier = Modifier.fillMaxSize(),
                        outerPadding = paddingValues,
                        glassBackdrop = glassBackdrop,
                        recordBackdrop = false,
                    )
                }
            }
        }

        GlassNavigationRail(
            items = glassItems,
            selectedIndex = mainPagerState.selectedPage,
            onSelect = { mainPagerState.animateToPage(it) },
            backdrop = glassBackdrop,
            state = railState,
            style = GlassDefaults.style(InstallerTheme.isDark),
        )

        AnimatedVisibility(
            visible = mainPagerState.selectedPage == 1,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(safeInsets.only(WindowInsetsSides.End + WindowInsetsSides.Bottom))
                .padding(end = 24.dp, bottom = 24.dp),
        ) {
            MiuixGlassNavigationAction(
                onClick = { navigator.push(Route.EditConfig(-1)) },
                backdrop = glassBackdrop,
                isDark = InstallerTheme.isDark,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                    contentDescription = stringResource(R.string.add),
                    modifier = Modifier.size(24.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun shouldExpandNavigationRail(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    return with(density) {
        windowInfo.containerSize.width.toDp() >= 1200.dp
    }
}

@Composable
private fun SettingsPagerContent(
    configCount: Int,
    modifier: Modifier = Modifier,
    mainPagerState: MainPagerState,
    navigationItems: List<NavigationItem>,
    snackbarHostState: SnackbarHostState,
    outerPadding: PaddingValues,
    glassBackdrop: MiuixLayerBackdrop?,
    // False when the caller records the backdrop layer itself.
    recordBackdrop: Boolean = true,
) {
    HorizontalPager(
        state = mainPagerState.pagerState,
        userScrollEnabled = true,
        overscrollEffect = null,
        beyondViewportPageCount = 1,
        modifier = modifier
            // The floating bar only samples this layer while blur is on.
            .then(if (recordBackdrop && glassBackdrop != null) Modifier.miuixLayerBackdrop(glassBackdrop) else Modifier),
    ) { page ->
        val useBlur = glassBackdrop != null
        when (page) {
            0 -> MiuixHomePage(
                enableBlur = useBlur,
                title = navigationItems[page].label,
                configCount = configCount,
                outerPadding = outerPadding,
                snackbarHostState = snackbarHostState,
                onNavigateToProfiles = { mainPagerState.animateToPage(1) },
            )

            1 -> MiuixAllPage(
                enableBlur = useBlur,
                title = navigationItems[page].label,
                outerPadding = outerPadding,
                snackbarHostState = snackbarHostState,
            )

            2 -> MiuixHistoryPage(
                enableBlur = useBlur,
                title = navigationItems[page].label,
                outerPadding = outerPadding,
            )

            3 -> MiuixPreferredPage(
                enableBlur = useBlur,
                title = navigationItems[page].label,
                outerPadding = outerPadding,
                snackbarHostState = snackbarHostState,
            )
        }
    }
}
