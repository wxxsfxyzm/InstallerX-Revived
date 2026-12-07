// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.installer.dialog

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.rosan.installer.R
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.installer.dialog.DialogSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.installer.dialog.DialogSettingsViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * COUI 版「安装对话框设置」页，状态与动作全部复用 [DialogSettingsViewModel]。
 *
 * 折衷说明：Material3 版里唯一的下拉字段（同名项比较展示方式）拆成两个
 * [CouiRadioTrailingItem] 选项，其余项一一对应到 [CouiSwitchItem]。
 */
@Composable
fun CouiDialogSettingsPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: DialogSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    CouiPageScaffold(
        title = stringResource(R.string.dialog_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        // --- 弹窗形态：半屏面板 / 传统对话框，自由切换 ---
        Group(title = stringResource(R.string.installer_dialog_style)) {
            CouiSwitchItem(
                title = stringResource(R.string.installer_use_sheet_panel),
                icon = AppIcons.Dialog,
                summary = stringResource(R.string.installer_use_sheet_panel_desc),
                checked = uiState.useSheetPanel,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeUseSheetPanel(it))
                },
            )
        }

        Group(title = stringResource(R.string.installer_settings_dialog_mode_options)) {
            CouiRadioTrailingItem(
                title = stringResource(R.string.install_comparison_show_all),
                icon = AppIcons.SingleLineSettingIcon,
                summary = stringResource(R.string.install_comparison_show_all_desc),
                selected = !uiState.hideIdenticalComparisons,
                onClick = {
                    viewModel.dispatch(DialogSettingsAction.ChangeHideIdenticalComparisons(false))
                },
            )
            CouiRowDivider()
            CouiRadioTrailingItem(
                title = stringResource(R.string.install_comparison_show_differences_only),
                icon = AppIcons.SingleLineSettingIcon,
                summary = stringResource(R.string.install_comparison_show_differences_only_desc),
                selected = uiState.hideIdenticalComparisons,
                onClick = {
                    viewModel.dispatch(DialogSettingsAction.ChangeHideIdenticalComparisons(true))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.version_compare_in_single_line),
                icon = AppIcons.SingleLineSettingIcon,
                summary = stringResource(R.string.version_compare_in_single_line_desc),
                checked = uiState.versionCompareInSingleLine,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeVersionCompareInSingleLine(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.sdk_compare_in_multi_line),
                icon = AppIcons.MultiLineSettingIcon,
                summary = stringResource(R.string.sdk_compare_in_multi_line_desc),
                checked = uiState.sdkCompareInMultiLine,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeSdkCompareInMultiLine(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.show_dialog_install_extended_menu),
                icon = AppIcons.MenuOpen,
                summary = stringResource(R.string.show_dialog_install_extended_menu_desc),
                checked = uiState.showDialogInstallExtendedMenu,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeShowDialogInstallExtendedMenu(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.show_intelligent_suggestion),
                icon = AppIcons.Suggestion,
                summary = stringResource(R.string.show_intelligent_suggestion_desc),
                checked = uiState.showSmartSuggestion,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeShowSuggestion(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.expand_temporary_settings_by_default),
                icon = AppIcons.MultiLineSettingIcon,
                summary = stringResource(R.string.expand_temporary_settings_by_default_desc),
                checked = uiState.expandTemporarySettingsByDefault,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeExpandTemporarySettingsByDefault(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.disable_notification_on_dismiss),
                icon = AppIcons.NotificationDisabled,
                summary = stringResource(R.string.close_notification_immediately_on_dialog_dismiss),
                checked = uiState.disableNotificationForDialogInstall,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeShowDisableNotification(it))
                },
            )
        }

        Group(title = stringResource(R.string.installer_settings_dialog_automation_options)) {
            CouiSwitchItem(
                title = stringResource(R.string.auto_background_install),
                icon = AppIcons.PressInstallBackground,
                summary = stringResource(R.string.auto_background_install_desc),
                checked = uiState.autoSilentInstall,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeAutoSilentInstall(it))
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.long_click_background_install),
                icon = AppIcons.PressInstallBackground,
                summary = stringResource(R.string.long_click_background_install_desc),
                checked = uiState.longClickBackgroundInstall,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeLongClickBackgroundInstall(it))
                },
            )
        }

        Group(title = stringResource(R.string.extras)) {
            CouiSwitchItem(
                title = stringResource(R.string.lab_tap_icon_to_share),
                icon = AppIcons.Share,
                summary = stringResource(R.string.lab_tap_icon_to_share_desc),
                checked = uiState.tapIconToShare,
                onCheckedChange = {
                    viewModel.dispatch(DialogSettingsAction.ChangeTapIconToShare(it))
                },
            )
        }
    }
}