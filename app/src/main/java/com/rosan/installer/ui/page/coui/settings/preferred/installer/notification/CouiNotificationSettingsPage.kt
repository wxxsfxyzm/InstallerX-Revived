// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.installer.notification

import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.installer.notification.NotificationSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.installer.notification.NotificationSettingsViewModel
import com.rosan.installer.ui.page.main.settings.preferred.installer.notification.NotificationStyle
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * COUI 版「通知设置」页，状态与动作全部复用 [NotificationSettingsViewModel]。
 *
 * 折衷说明：
 * - 通知样式与成功通知自动清除时间用 [CouiRadioTrailingItem] 全量列出（原为下拉菜单）；
 * - MI 岛阻塞间隔原来是 50..350 的连续数字选择器，这里按 50ms 步进枚举成 7 个档位。
 */
@Composable
fun CouiNotificationSettingsPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: NotificationSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    val capabilityProvider = koinInject<DeviceCapabilityProvider>()
    val isModernEligible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
    val isMiIslandSupported = capabilityProvider.isSupportMiIsland

    val styleOptions = remember(isModernEligible, isMiIslandSupported) {
        buildList {
            add(NotificationStyle.STANDARD)
            if (isModernEligible) add(NotificationStyle.LIVE_ACTIVITY)
            if (isMiIslandSupported) add(NotificationStyle.MI_ISLAND)
        }
    }
    val isStyleSelectionEnabled = isModernEligible || isMiIslandSupported
    val activeStyle = if (styleOptions.contains(uiState.currentStyle)) {
        uiState.currentStyle
    } else {
        NotificationStyle.STANDARD
    }
    val autoClearOptions = remember { listOf(0, 3, 5, 10, 15, 20, 30) }
    val miIslandIntervalOptions = remember { (1..7).map { it * 50 } }

    CouiPageScaffold(
        title = stringResource(R.string.notification_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        Group(title = stringResource(R.string.notification_style)) {
            if (isStyleSelectionEnabled) {
                styleOptions.forEachIndexed { index, style ->
                    if (index > 0) CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = stringResource(notificationStyleLabelRes(style)),
                        icon = AppIcons.Palette,
                        selected = activeStyle == style,
                        onClick = {
                            viewModel.dispatch(NotificationSettingsAction.ChangeStyle(style))
                        },
                    )
                }
            } else {
                CouiBaseItem(
                    title = stringResource(R.string.notification_style),
                    icon = AppIcons.Palette,
                    summary = stringResource(R.string.notification_style_unsupported_desc),
                    enabled = false,
                )
            }

            if (activeStyle == NotificationStyle.MI_ISLAND) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.lab_mi_island_bypass_restriction),
                    icon = AppIcons.Bypass,
                    summary = stringResource(R.string.lab_mi_island_bypass_restriction_desc),
                    checked = uiState.miIslandBypassRestriction,
                    onCheckedChange = {
                        viewModel.dispatch(
                            NotificationSettingsAction.ChangeMiIslandBypassRestriction(it),
                        )
                    },
                )
                if (uiState.miIslandBypassRestriction) {
                    CouiRowDivider()
                    CouiBaseItem(
                        title = stringResource(R.string.lab_mi_island_countdown),
                        icon = AppIcons.StopWatch,
                        summary = stringResource(R.string.lab_mi_island_countdown_desc),
                        enabled = false,
                    )
                    miIslandIntervalOptions.forEach { interval ->
                        CouiRowDivider()
                        CouiRadioTrailingItem(
                            title = "$interval ms",
                            icon = AppIcons.Timer,
                            selected = uiState.miIslandBlockingInterval == interval,
                            onClick = {
                                viewModel.dispatch(
                                    NotificationSettingsAction.ChangeMiIslandBlockingInterval(interval),
                                )
                            },
                        )
                    }
                }
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.lab_mi_island_outer_glow),
                    icon = AppIcons.Glow,
                    summary = stringResource(R.string.lab_mi_island_outer_glow_desc),
                    checked = uiState.miIslandOuterGlow,
                    onCheckedChange = {
                        viewModel.dispatch(NotificationSettingsAction.ChangeMiIslandOuterGlow(it))
                    },
                )
            }
        }

        Group(title = stringResource(R.string.config_label_preferences)) {
            CouiSwitchItem(
                title = stringResource(R.string.show_dialog_when_pressing_notification),
                icon = AppIcons.Dialog,
                summary = stringResource(R.string.change_notification_touch_behavior),
                checked = uiState.showDialogOnPress,
                onCheckedChange = {
                    viewModel.dispatch(NotificationSettingsAction.ChangeShowDialogOnPress(it))
                },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.installer_settings_auto_clear_success_notification),
                icon = AppIcons.Timer,
                summary = if (uiState.successAutoClearSeconds == 0) {
                    stringResource(R.string.installer_settings_auto_clear_time_never_desc)
                } else {
                    stringResource(
                        R.string.installer_settings_auto_clear_time_seconds_format_desc,
                        uiState.successAutoClearSeconds,
                    )
                },
                enabled = false,
            )
            autoClearOptions.forEach { seconds ->
                CouiRowDivider()
                CouiRadioTrailingItem(
                    title = if (seconds == 0) {
                        stringResource(R.string.installer_settings_auto_clear_time_never)
                    } else {
                        stringResource(R.string.installer_settings_auto_clear_time_seconds_format, seconds)
                    },
                    selected = uiState.successAutoClearSeconds == seconds,
                    icon = AppIcons.Timer,
                    onClick = {
                        viewModel.dispatch(NotificationSettingsAction.ChangeAutoClearSeconds(seconds))
                    },
                )
            }
        }
    }
}

private fun notificationStyleLabelRes(style: NotificationStyle): Int = when (style) {
    NotificationStyle.STANDARD -> R.string.notification_style_standard
    NotificationStyle.LIVE_ACTIVITY -> R.string.notification_style_live_activity
    NotificationStyle.MI_ISLAND -> R.string.notification_style_mi_island
}