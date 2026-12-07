// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.itos.coui.layout.CouiPageDefaults
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.rosan.installer.R
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiRowIcon
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.home.HomePageViewAction
import com.rosan.installer.ui.page.main.settings.home.HomePageViewModel
import com.rosan.installer.ui.page.main.settings.home.HomePageViewState
import com.rosan.installer.ui.page.main.widget.util.OnLifecycleEvent
import org.koin.androidx.compose.koinViewModel

/** COUI 首页：状态卡 + 统计 + 设备信息 + 了解更多，数据与动作完全复用 HomePageViewModel。 */
@Composable
fun CouiHomePage(
    viewModel: HomePageViewModel = koinViewModel(),
    configCount: Int = 0,
    onNavigateToProfiles: () -> Unit = {},
) {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    OnLifecycleEvent(event = Lifecycle.Event.ON_RESUME) {
        viewModel.dispatch(HomePageViewAction.RefreshActivateStatus)
    }

    val colors = CouiTheme.colorScheme
    CouiPageScaffold(title = stringResource(R.string.home), scroll = scroll) {
        Column(Modifier.fillMaxWidth()) {
        CouiHomeStatusCard(uiState, onClick = { navigator.push(Route.DefaultInstaller) })
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CouiPageDefaults.horizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CouiStatCard(
                modifier = Modifier.weight(1f),
                value = uiState.availableAuthorizerCount.toString(),
                label = stringResource(R.string.home_stat_authorizers),
                icon = AppIcons.Authorizer,
                onClick = { navigator.push(Route.Priv) },
            )
            CouiStatCard(
                modifier = Modifier.weight(1f),
                value = configCount.toString(),
                label = stringResource(R.string.home_stat_profiles),
                icon = AppIcons.Rule,
                onClick = onNavigateToProfiles,
            )
        }
        Spacer(Modifier.height(12.dp))
        Group(title = stringResource(R.string.home_device_info_title)) {
            CouiBaseItem(
                title = stringResource(R.string.home_device_info_model),
                summary = uiState.deviceName,
                icon = AppIcons.Android,
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.home_device_info_system),
                summary = DeviceConfig.systemVersion,
                icon = AppIcons.Developer,
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.home_device_info_active_authorizer),
                summary = couiAuthorizerSummary(uiState),
                icon = AppIcons.Authorizer,
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.home_device_info_default_installer),
                summary = uiState.defaultInstaller,
                icon = AppIcons.Launcher,
            )
        }
        Spacer(Modifier.height(12.dp))
        Group(title = stringResource(R.string.home_learn_more_title)) {
            CouiBaseItem(
                title = stringResource(R.string.home_learn_more_installerx_title),
                summary = stringResource(R.string.home_learn_more_installerx_desc),
                icon = AppIcons.Info,
                onClick = {
                    uriHandler.openUri("https://wxxsfxyzm.github.io/InstallerX-Revived-Website/")
                },
            )
        }
        Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun couiAuthorizerSummary(uiState: HomePageViewState): String = when {
    uiState.globalAuthorizer == Authorizer.Customize ->
        uiState.customizeAuthorizer
            .takeIf { it.isNotBlank() }
            ?.let { stringResource(R.string.config_authorizer_command_desc, it) }
            ?: stringResource(R.string.config_authorizer_customize)

    uiState.isSystemApp -> stringResource(R.string.working_status_system_installer)

    uiState.globalAuthorizer == Authorizer.Shizuku -> {
        stringResource(R.string.config_authorizer_shizuku) + " " + when {
            uiState.shizukuAuthorized -> "(${uiState.shizukuMode.desc})"
            uiState.shizukuAvailable -> "(${stringResource(R.string.shizuku_not_authorized)})"
            else -> "(${stringResource(R.string.shizuku_not_available)})"
        }
    }

    uiState.globalAuthorizer == Authorizer.Root -> {
        stringResource(R.string.config_authorizer_root) + " " + if (uiState.rootMode != RootMode.None) {
            "(${uiState.rootMode.name})"
        } else {
            "(${stringResource(R.string.unavailable)})"
        }
    }

    uiState.globalAuthorizer == Authorizer.Dhizuku -> {
        stringResource(R.string.config_authorizer_dhizuku) + " " + when {
            uiState.dhizukuAuthorized -> "(${stringResource(R.string.activate)})"
            uiState.dhizukuAvailable -> "(${stringResource(R.string.dhizuku_not_authorized)})"
            else -> "(${stringResource(R.string.dhizuku_not_available)})"
        }
    }

    else -> stringResource(R.string.config_authorizer_none)
}

@Composable
private fun CouiHomeStatusCard(
    uiState: HomePageViewState,
    onClick: () -> Unit,
) {
    val active = uiState.isDefaultInstaller || uiState.isSystemApp
    val colors = CouiTheme.colorScheme
    val title = stringResource(
        when {
            uiState.isSystemApp -> R.string.working_status_system_installer
            uiState.isDefaultInstaller -> R.string.working_status_default_installer
            else -> R.string.working_status_not_default_installer
        },
    )
    val summary = stringResource(
        when {
            uiState.isSystemApp -> R.string.working_status_system_installer_desc
            uiState.isDefaultInstaller -> R.string.working_status_default_installer_desc
            else -> R.string.working_status_not_default_installer_click_details
        },
    )
    // 卡片色必须用 card（列表卡片语义）：深色模式 card=10% 白浮层，container=#333 是
    // 菜单等顶层容器的色，浅色两者同为白掩盖了这个 bug，深色下会突出一块实心灰。
    // 激活状态用 accent 淡染表达，两种模式都与列表卡片保持同一明度层级。
    CouiTipCard(
        title = title,
        summary = summary,
        container = if (active) {
            // 深浅模式统一的强调底：同一透明度，避免两种模式差异过大
            colors.accent.copy(alpha = 0.16f)
        } else {
            colors.card
        },
        contentColor = colors.onSurface,
        onClick = onClick,
    )
}

@Composable
private fun CouiStatCard(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val colors = CouiTheme.colorScheme
    Row(
        modifier = modifier
            // 与 COUI Group 卡片同一形状与行内边距
            .clip(CouiPageDefaults.shape)
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = CouiPageDefaults.rowPadding, vertical = 14.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = value, kind = CouiTextKind.HomeTitle, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(text = label, kind = CouiTextKind.ItemSummary, color = colors.onSurfaceVariant)
        }
        CouiRowIcon(icon)
    }
}
