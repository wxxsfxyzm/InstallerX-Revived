// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.installer.authorizer

import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.installer.authorizer.AuthorizerCustAction
import com.rosan.installer.ui.page.main.settings.preferred.installer.authorizer.AuthorizerCustViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * COUI 版「授权器自定义」页，状态与动作全部复用 [AuthorizerCustViewModel]。
 *
 * 折衷说明：Material3 版的「关闭会话倒计时」是 1..10 的数字选择器（IntNumberPickerWidget），
 * 这里改用 [CouiRadioTrailingItem] 把 1..10 全部列出；M3 版本本身也没有命令输入 / 测试按钮，
 * 因此本页按真实功能（开关 + 倒计时）实现。
 */
@Composable
fun CouiAuthorizerCustPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: AuthorizerCustViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    val capabilityProvider = koinInject<DeviceCapabilityProvider>()
    val isSystemApp = capabilityProvider.isSystemApp
    val showInstallWithoutUserAction =
        !isSystemApp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    CouiPageScaffold(
        title = stringResource(R.string.authorizer_customization),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        if (isSystemApp || showInstallWithoutUserAction) {
            Group(
                title = if (isSystemApp) {
                    stringResource(R.string.working_status_system_installer)
                } else {
                    stringResource(R.string.config_authorizer_none)
                },
            ) {
                if (isSystemApp) {
                    CouiSwitchItem(
                        title = stringResource(R.string.config_always_use_root_in_system),
                        summary = stringResource(R.string.config_always_use_root_in_system_desc),
                        checked = uiState.alwaysUseRootInSystem,
                        onCheckedChange = {
                            viewModel.dispatch(
                                AuthorizerCustAction.ChangeAlwaysUseRootInSystem(it),
                            )
                        },
                    )
                }
                if (showInstallWithoutUserAction) {
                    if (isSystemApp) CouiRowDivider()
                    CouiSwitchItem(
                        title = stringResource(R.string.lab_install_without_user_action),
                        summary = stringResource(R.string.lab_install_without_user_action_desc),
                        checked = uiState.allowInstallWithoutUserAction,
                        onCheckedChange = {
                            viewModel.dispatch(
                                AuthorizerCustAction.ChangeAllowInstallWithoutUserAction(it),
                            )
                        },
                    )
                }
            }
        }

        if (!isSystemApp) {
            Group(title = stringResource(R.string.extras)) {
                CouiBaseItem(
                    title = stringResource(R.string.close_session_countdown),
                    summary = stringResource(R.string.close_session_countdown_desc),
                    enabled = false,
                )
                (1..10).forEach { countDown ->
                    CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = countDown.toString(),
                        selected = uiState.closeSessionCountDown == countDown,
                        onClick = {
                            viewModel.dispatch(
                                AuthorizerCustAction.ChangeCloseSessionCountDown(countDown),
                            )
                        },
                    )
                }
            }
        }
    }
}