// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.lab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiConfirmDialog
import com.rosan.installer.ui.page.coui.widgets.CouiContentDialog
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.preferred.lab.LabSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.lab.LabSettingsViewModel
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel

/** COUI 版实验室页，复用 [LabSettingsViewModel]。智能授权回退列表用对话框内的开关行编辑。 */
@Composable
fun CouiLabPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel: LabSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    var showSmartAuthorizerDialog by remember { mutableStateOf(false) }
    var showNonAdbConfirmation by remember { mutableStateOf(false) }

    if (showNonAdbConfirmation) {

        CouiConfirmDialog(
            title = stringResource(R.string.lab_shizuku_non_adb_install),
            message = stringResource(R.string.lab_shizuku_non_adb_install_confirmation, context.packageName),
            confirmText = stringResource(R.string.confirm),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                showNonAdbConfirmation = false
                viewModel.dispatch(LabSettingsAction.LabChangeShizukuNonAdbInstall(true))
            },
            onDismiss = { showNonAdbConfirmation = false },
        )
    }

    if (showSmartAuthorizerDialog) {

        CouiContentDialog(
            title = stringResource(R.string.config_smart_authorizer_fallback_list),
            confirmText = stringResource(R.string.close),
            onConfirm = { showSmartAuthorizerDialog = false },
            onDismiss = { showSmartAuthorizerDialog = false },
        ) {
            uiState.smartAuthorizerCandidates.forEachIndexed { index, candidate ->
                if (index > 0) CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(candidate.authorizer.displayNameRes),
                    icon = AppIcons.Authorizer,
                    checked = candidate.enabled,
                    onCheckedChange = { enabled ->
                        if (!enabled && candidate.enabled &&
                            uiState.smartAuthorizerCandidates.count { it.enabled } <= 1
                        ) {
                            context.toast(R.string.config_smart_authorizer_must_choose_one)
                        } else {
                            viewModel.dispatch(
                                LabSettingsAction.LabChangeSmartAuthorizerCandidates(
                                    uiState.smartAuthorizerCandidates.map {
                                        if (it.authorizer == candidate.authorizer) {
                                            it.copy(enabled = enabled)
                                        } else {
                                            it
                                        }
                                    },
                                ),
                            )
                        }
                    },
                )
            }
        }
    }

    CouiPageScaffold(
        title = stringResource(R.string.lab),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        CouiTipCard(
            title = stringResource(R.string.lab),
            summary = stringResource(R.string.lab_tip),
        )

        Group(title = stringResource(R.string.config_authorizer)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_try_multiple_authorizers_on_install),
                icon = AppIcons.Authorizer,
                summary = stringResource(R.string.config_try_multiple_authorizers_on_install_desc),
                checked = uiState.tryMultipleAuthorizersOnInstall,
                onCheckedChange = {
                    viewModel.dispatch(LabSettingsAction.LabChangeTryMultipleAuthorizersOnInstall(it))
                },
            )
            if (uiState.tryMultipleAuthorizersOnInstall) {
                CouiRowDivider()
                CouiBaseItem(
                    title = stringResource(R.string.config_smart_authorizer_fallback_list),
                    icon = AppIcons.Authorizer,
                    summary = uiState.smartAuthorizerCandidates
                        .filter { it.enabled }
                        .map { stringResource(it.authorizer.displayNameRes) }
                        .joinToString("->"),
                    onClick = { showSmartAuthorizerDialog = true },
                )
            }
        }

        Group(title = stringResource(R.string.config_authorizer_root)) {
            CouiSwitchItem(
                title = stringResource(R.string.lab_module_flashing),
                icon = AppIcons.Root,
                summary = stringResource(R.string.lab_module_flashing_desc),
                checked = uiState.labRootEnableModuleFlash,
                onCheckedChange = {
                    if (it) {
                        viewModel.dispatch(LabSettingsAction.LabChangeRootModuleFlash(true))
                    } else {
                        viewModel.dispatch(LabSettingsAction.LabChangeRootModuleFlash(false))
                    }
                },
            )
            if (uiState.labRootEnableModuleFlash) {
                CouiRowDivider()
                RootMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = mode.name,
                        icon = AppIcons.RootMethod,
                        selected = uiState.labRootMode == mode,
                        onClick = {
                            viewModel.dispatch(LabSettingsAction.LabChangeRootImplementation(mode))
                        },
                    )
                }
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.lab_module_flashing_show_art),
                    icon = AppIcons.Terminal,
                    summary = stringResource(R.string.lab_module_flashing_show_art_desc),
                    checked = uiState.labRootShowModuleArt,
                    onCheckedChange = {
                        viewModel.dispatch(LabSettingsAction.LabChangeRootShowModuleArt(it))
                    },
                )
            }
        }

        Group(title = stringResource(R.string.lab_compatibility)) {
            CouiSwitchItem(
                title = stringResource(R.string.lab_shizuku_non_adb_install),
                icon = AppIcons.Authorizer,
                summary = stringResource(R.string.lab_shizuku_non_adb_install_desc),
                checked = uiState.labShizukuNonAdbInstall,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        showNonAdbConfirmation = true
                    } else {
                        viewModel.dispatch(LabSettingsAction.LabChangeShizukuNonAdbInstall(false))
                    }
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.lab_enable_abi_override),
                icon = AppIcons.Authorizer,
                summary = stringResource(R.string.lab_enable_abi_override_desc),
                checked = uiState.labEnableAbiOverride,
                onCheckedChange = {
                    viewModel.dispatch(LabSettingsAction.LabChangeEnableAbiOverride(it))
                },
            )
            if (uiState.labEnableAbiOverride) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.lab_try_different_architecture),
                    icon = AppIcons.Authorizer,
                    summary = stringResource(R.string.lab_try_different_architecture_desc),
                    checked = uiState.labTryDifferentArchitecture,
                    onCheckedChange = {
                        viewModel.dispatch(LabSettingsAction.LabChangeTryDifferentArchitecture(it))
                    },
                )
            }
        }

        if (AppConfig.isRespectPlatformInstallPolicyAvailable) {
            Group(title = stringResource(R.string.lab_unstable_features)) {
                CouiSwitchItem(
                    title = stringResource(R.string.lab_respect_platform_install_policy),
                    icon = AppIcons.InstallRequester,
                    summary = stringResource(R.string.lab_respect_platform_install_policy_desc),
                    checked = uiState.labRespectPlatformInstallPolicy,
                    onCheckedChange = {
                        viewModel.dispatch(LabSettingsAction.LabChangeRespectPlatformInstallPolicy(it))
                    },
                )
            }
        }
    }
}