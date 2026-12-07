// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.PaddingValues
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.floatingactionbutton.CouiFabColor
import com.itos.coui.floatingactionbutton.CouiFabDefaults
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Scaffold
import com.itos.coui.navigation.CouiNavigationBarAction
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.navigation.NavigationBar
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.preferences.ThemeState
import com.rosan.installer.domain.settings.repository.ConfigRepository
import com.rosan.installer.ui.page.main.settings.SettingsSharedViewModel
import com.rosan.installer.ui.page.coui.settings.config.CouiAllPage
import com.rosan.installer.ui.page.coui.settings.history.CouiHistoryPage
import com.rosan.installer.ui.page.coui.settings.home.CouiHomePage
import com.rosan.installer.ui.page.coui.settings.preferred.CouiPreferredPage
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/**
 * COUI（ColorOS 17 凝光）风格的主界面壳层。
 *
 * 结构对齐 COUI Demo：Scaffold + 底部悬浮 NavigationBar，内容区为可横滑的分页。
 * 分页内容沿用既有的四个设置页，视觉配色由 COUI 主题派生。
 */
@Composable
fun CouiMainPageWrapper(uiState: ThemeState, sharedViewModel: SettingsSharedViewModel) {
    val sharedState by sharedViewModel.state.collectAsStateWithLifecycle()
    val dark = CouiTheme.isDark
    val navigator = LocalNavigator.current
    val colors = CouiTheme.colorScheme

    val configRepo = koinInject<ConfigRepository>()
    val configCountFlow = remember { configRepo.flowAll().map { it.size } }
    val configCount by configCountFlow.collectAsStateWithLifecycle(initialValue = 0)

    val homeLabel = stringResource(R.string.home)
    val configLabel = stringResource(R.string.config)
    val historyLabel = stringResource(R.string.history)
    val preferredLabel = stringResource(R.string.preferred)

    val pagerState = rememberPagerState(
        initialPage = sharedState.lastMainPageIndex,
        pageCount = { 4 },
    )
    val mainPagerState = rememberMainPagerState(pagerState)
    val currentPage = mainPagerState.pagerState.currentPage
    val settledPage = mainPagerState.pagerState.settledPage

    LaunchedEffect(currentPage) { mainPagerState.syncPage() }
    LaunchedEffect(settledPage) {
        if (sharedState.lastMainPageIndex != settledPage) {
            sharedViewModel.updateLastMainPageIndex(settledPage)
        }
    }

    MainScreenBackHandler(
        mainPagerState = mainPagerState,
        navController = LocalNavigator.current,
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        bottomBar = {
            NavigationBar(
                renderer = remember { CouiFloatingRenderer() },
                items = listOf(
                    CouiNavigationItem(homeLabel, CouiIcons.Filled.Grid, CouiIcons.Filled.Grid),
                    CouiNavigationItem(configLabel, CouiIcons.Filled.ListFilter, CouiIcons.Filled.ListFilter),
                    CouiNavigationItem(historyLabel, CouiIcons.Filled.Radar, CouiIcons.Filled.Radar),
                    CouiNavigationItem(preferredLabel, CouiIcons.Filled.Setting, CouiIcons.Filled.Setting),
                ),
                selectedIndex = pagerState.currentPage,
                // 配置页在导航栏右侧提供「新建档案」的加号 FAB，与 COUI demo 的右附件一致
                rightAction = CouiNavigationBarAction(
                    icon = CouiIcons.Filled.Add,
                    contentDescription = stringResource(R.string.add),
                    onClick = { navigator.push(Route.EditConfig(-1)) },
                    visible = pagerState.currentPage == 1,
                    style = CouiNavigationBarDefaults.coloredActionStyle(
                        containerColor = CouiFabDefaults.containerColor(CouiFabColor.Notes, dark),
                        dark = dark,
                    ),
                ),
                dark = dark,
                onSelection = { index: Int -> mainPagerState.animateToPage(index) },
            )
        },
    ) { inner ->
        val outerPadding = PaddingValues(
            top = inner.calculateTopPadding(),
            bottom = inner.calculateBottomPadding(),
        )
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = true,
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = androidx.compose.ui.Alignment.Top,
        ) { page ->
            when (page) {
                0 -> CouiHomePage(
                    configCount = configCount,
                    onNavigateToProfiles = { mainPagerState.animateToPage(1) },
                )

                1 -> CouiAllPage()

                2 -> CouiHistoryPage()

                3 -> CouiPreferredPage()
            }
        }
    }
}