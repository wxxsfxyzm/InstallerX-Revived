// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.config.edit

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.BiometricAuthMode
import com.rosan.installer.domain.settings.model.config.DexoptMode
import com.rosan.installer.domain.settings.model.config.InstallMode
import com.rosan.installer.domain.settings.model.config.InstallReason
import com.rosan.installer.domain.settings.model.config.InstallRequesterMode
import com.rosan.installer.domain.settings.model.config.InstallerMode
import com.rosan.installer.domain.settings.model.config.PackageSource
import com.rosan.installer.domain.settings.model.config.ToastMode
import com.rosan.installer.domain.settings.repository.ConfigRepository
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiTopActionButton
import com.rosan.installer.ui.page.coui.widgets.CouiConfirmDialog
import com.rosan.installer.ui.page.coui.widgets.CouiEditableItem
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRoundIconButton
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.config.edit.EditViewAction
import com.rosan.installer.ui.page.main.settings.config.edit.EditViewEvent
import com.rosan.installer.ui.page.main.settings.config.edit.EditViewModel
import com.rosan.installer.ui.util.isNoneActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * COUI 版「配置档案编辑」页，状态与动作全部复用 [EditViewModel]。
 *
 * 折衷说明（与 Material3 / Miuix 版的行为差异）：
 * - 文本字段（名称 / 描述 / 自定义授权命令 / 声明安装器 / 声明请求方）用只读 [CouiBaseItem]
 *   展示当前值，点击不弹输入框，COUI 组件库没有对应输入控件；
 * - 枚举与数值可选字段用 [CouiRadioTrailingItem] 全量铺开，不再用下拉菜单；
 * - 删除动作放在列表末尾（默认档案不可删除），复用 [ConfigRepository.deleteWithScopes]。
 */
@Composable
fun CouiEditPage(id: Long?, useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel: EditViewModel = koinViewModel { parametersOf(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dispatch = viewModel::dispatch
    val scroll = rememberScrollState()

    val capabilityProvider = koinInject<DeviceCapabilityProvider>()
    val configRepository: ConfigRepository = koinInject()
    val scope = rememberCoroutineScope()

    // 未保存 / 校验错误的事件与信息提示（COUI 没有 Snackbar 组件，用 TipCard 兜底）。
    var tip by remember { mutableStateOf<String?>(null) }
    val unknownErrorString = stringResource(R.string.installer_unknown_error)
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is EditViewEvent.SnackBar -> {
                    tip = event.messageResId?.let { context.getString(it) }
                        ?: event.message
                        ?: unknownErrorString
                }

                is EditViewEvent.Saved -> navigator.pop()
            }
        }
    }

    var showAutoApproveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    // 默认档案不允许删除，与配置列表页保持一致。
    var deletable by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        deletable = id != null &&
            withContext(Dispatchers.IO) { configRepository.findDefault()?.id != id }
    }

    if (showAutoApproveDialog) {

        CouiConfirmDialog(
            title = stringResource(R.string.warning),
            message = stringResource(R.string.config_auto_approve_session_warning),
            confirmText = stringResource(R.string.confirm),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                showAutoApproveDialog = false
                dispatch(EditViewAction.ChangeDataAutoApproveSession(true))
            },
            onDismiss = { showAutoApproveDialog = false },
        )
    }

    if (showDeleteDialog) {

        CouiConfirmDialog(
            title = stringResource(R.string.delete),
            message = state.data.name,
            confirmText = stringResource(R.string.confirm),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                showDeleteDialog = false
                val configId = id
                if (configId == null) {
                    navigator.pop()
                } else {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            configRepository.find(configId)?.let {
                                configRepository.deleteWithScopes(it)
                            }
                        }
                        navigator.pop()
                    }
                }
            },
            onDismiss = { showDeleteDialog = false },
        )
    }

    val data = state.data
    val isDhizuku = state.isDhizukuAuthorizerActive
    val isAtLeastTiramisu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val isAtLeastUpsideDownCake = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    CouiPageScaffold(
        title = stringResource(if (id == null) R.string.add else R.string.update),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
        actions = {
            CouiTopActionButton(
                vector = AppIcons.Check,
                contentDescription = stringResource(R.string.save),
                onClick = { dispatch(EditViewAction.SaveData) },
            )
        },
    ) {
        tip?.let { message ->
            CouiTipCard(title = message)
        }

        // --- 基本设置 ---
        Group(title = stringResource(R.string.config_label_main_settings)) {
            CouiEditableItem(
                title = stringResource(R.string.config_name),
                value = data.name,
                onValueChange = { dispatch(EditViewAction.ChangeDataName(it)) },
            )
            CouiRowDivider()
            CouiEditableItem(
                title = stringResource(R.string.config_description),
                value = data.description,
                onValueChange = { dispatch(EditViewAction.ChangeDataDescription(it)) },
            )
            CouiRowDivider()

            // 授权器：全量列出，Global 指向全局授权器。
            val authorizers = buildList {
                add(Authorizer.Global)
                if (capabilityProvider.isSessionInstallSupported) add(Authorizer.None)
                add(Authorizer.Root)
                add(Authorizer.Shizuku)
                add(Authorizer.Dhizuku)
                add(Authorizer.Customize)
            }
            val globalAuthorizerName = if (
                state.globalAuthorizer == Authorizer.None && capabilityProvider.isSystemApp
            ) {
                stringResource(R.string.working_status_system_installer)
            } else {
                stringResource(state.globalAuthorizer.displayNameRes)
            }
            authorizers.forEach { authorizer ->
                val title = if (authorizer == Authorizer.None && capabilityProvider.isSystemApp) {
                    stringResource(R.string.working_status_system_installer)
                } else {
                    stringResource(authorizer.displayNameRes)
                }
                val summary = if (authorizer == Authorizer.Global) {
                    val globalDesc =
                        stringResource(R.string.config_authorizer_global_desc, globalAuthorizerName)
                    if (state.globalAuthorizer == Authorizer.Customize &&
                        state.globalCustomizeAuthorizer.isNotBlank()
                    ) {
                        "$globalDesc\n" + stringResource(
                            R.string.config_authorizer_command_desc,
                            state.globalCustomizeAuthorizer,
                        )
                    } else {
                        globalDesc
                    }
                } else {
                    null
                }
                CouiRadioTrailingItem(
                    title = title,
                    summary = summary,
                    selected = data.authorizer == authorizer,
                    icon = AppIcons.Authorizer,
                    onClick = { dispatch(EditViewAction.ChangeDataAuthorizer(authorizer)) },
                )
                CouiRowDivider()
            }
            if (data.authorizerCustomize) {
                CouiEditableItem(
                    title = stringResource(R.string.config_authorizer_customize),
                    value = data.customizeAuthorizer,
                    onValueChange = { dispatch(EditViewAction.ChangeDataCustomizeAuthorizer(it)) },
                )
                CouiRowDivider()
            }

            // 安装模式
            InstallMode.entries.forEach { mode ->
                CouiRadioTrailingItem(
                    title = stringResource(installModeLabelRes(mode)),
                    icon = AppIcons.InstallMode,
                    selected = data.installMode == mode,
                    onClick = { dispatch(EditViewAction.ChangeDataInstallMode(mode)) },
                )
                CouiRowDivider()
            }

            CouiSwitchItem(
                title = stringResource(R.string.config_auto_approve_session),
                icon = AppIcons.Active,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(
                        if (state.labRespectPlatformInstallPolicy) {
                            R.string.config_auto_approve_session_disabled_desc
                        } else {
                            R.string.config_auto_approve_session_desc
                        },
                    ),
                ),
                checked = data.autoApproveSession,
                enabled = !isDhizuku && !state.labRespectPlatformInstallPolicy,
                onCheckedChange = { checked ->
                    if (checked) showAutoApproveDialog = true
                    else dispatch(EditViewAction.ChangeDataAutoApproveSession(false))
                },
            )

            if (state.globalInstallerBiometricAuthMode == BiometricAuthMode.FollowConfig) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.installer_settings_require_biometric_auth),
                    icon = AppIcons.BiometricAuth,
                    summary = stringResource(R.string.installer_settings_require_biometric_auth_desc),
                    checked = data.requireBiometricAuth,
                    onCheckedChange = { dispatch(EditViewAction.ChangeRequireBiometricAuth(it)) },
                )
            }

            CouiRowDivider()
            // Toast 模式
            ToastMode.entries.forEach { mode ->
                CouiRadioTrailingItem(
                    title = stringResource(toastModeLabelRes(mode)),
                    icon = AppIcons.Toast,
                    selected = data.toastMode == mode,
                    onClick = { dispatch(EditViewAction.ChangeDataToastMode(mode)) },
                )
                CouiRowDivider()
            }
        }

        if (isNoneActive(data.authorizer, state.globalAuthorizer)) {
            CouiTipCard(
                title = stringResource(R.string.config_authorizer_none),
                summary = stringResource(R.string.config_authorizer_none_tips),
            )
        }

        // --- 安装器设置 ---
        Group(title = stringResource(R.string.config_label_installer_settings)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_customize_user),
                icon = AppIcons.InstallUser,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(R.string.config_customize_user_desc),
                ),
                checked = data.enableCustomizeUser,
                enabled = !isDhizuku,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataCustomizeUser(it)) },
            )
            if (data.enableCustomizeUser && !isDhizuku) {
                state.availableUsers.forEach { (userId, name) ->
                    CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = name,
                        icon = AppIcons.InstallUser,
                        summary = userId.toString(),
                        selected = data.targetUserId == userId,
                        onClick = { dispatch(EditViewAction.ChangeDataTargetUserId(userId)) },
                    )
                }
                if (!state.availableUsers.containsKey(data.targetUserId)) {
                    CouiRowDivider()
                    CouiBaseItem(
                        title = stringResource(R.string.config_target_user),
                        icon = AppIcons.InstallUser,
                        summary = stringResource(R.string.config_user_not_found),
                        enabled = false,
                    )
                }
            }
            CouiRowDivider()

            CouiSwitchItem(
                title = stringResource(R.string.config_customize_install_reason),
                icon = AppIcons.InstallReason,
                summary = stringResource(
                    if (state.labRespectPlatformInstallPolicy) {
                        R.string.config_customize_install_reason_disabled_desc
                    } else {
                        R.string.config_customize_install_reason_desc
                    },
                ),
                checked = data.enableCustomizeInstallReason,
                enabled = !state.labRespectPlatformInstallPolicy,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataEnableCustomizeInstallReason(it)) },
            )
            if (data.enableCustomizeInstallReason && !state.labRespectPlatformInstallPolicy) {
                InstallReason.entries.forEach { reason ->
                    CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = stringResource(installReasonLabelRes(reason)),
                        icon = AppIcons.InstallReason,
                        selected = data.installReason == reason,
                        onClick = { dispatch(EditViewAction.ChangeDataInstallReason(reason)) },
                    )
                }
            }
            CouiRowDivider()

            if (isAtLeastTiramisu) {
                CouiSwitchItem(
                    title = stringResource(R.string.config_customize_package_source),
                    icon = AppIcons.InstallPackageSource,
                    summary = stringResource(
                        if (state.labRespectPlatformInstallPolicy) {
                            R.string.config_customize_package_source_disabled_desc
                        } else {
                            R.string.config_customize_package_source_desc
                        },
                    ),
                    checked = data.enableCustomizePackageSource,
                    enabled = !state.labRespectPlatformInstallPolicy,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataEnableCustomizePackageSource(it)) },
                )
                if (data.enableCustomizePackageSource && !state.labRespectPlatformInstallPolicy) {
                    PackageSource.entries.forEach { source ->
                        CouiRowDivider()
                        CouiRadioTrailingItem(
                            title = stringResource(packageSourceLabelRes(source)),
                            icon = AppIcons.InstallPackageSource,
                            selected = data.packageSource == source,
                            onClick = { dispatch(EditViewAction.ChangeDataPackageSource(source)) },
                        )
                    }
                }
                CouiRowDivider()
            }

            // 声明安装请求方
            CouiBaseItem(
                title = stringResource(R.string.config_declare_install_requester),
                icon = AppIcons.InstallSource,
                summary = stringResource(
                    if (data.errorInstallRequester) {
                        R.string.config_declare_install_requester_error_desc
                    } else {
                        R.string.config_declare_install_requester_desc
                    },
                ),
            )
            InstallRequesterMode.entries.forEach { mode ->
                CouiRowDivider()
                CouiRadioTrailingItem(
                    title = stringResource(installRequesterModeLabelRes(mode)),
                    icon = AppIcons.InstallSource,
                    selected = data.installRequesterMode == mode,
                    onClick = { dispatch(EditViewAction.ChangeDataInstallRequesterMode(mode)) },
                )
            }
            if (data.installRequesterMode == InstallRequesterMode.Custom) {
                CouiRowDivider()
                CouiEditableItem(
                    title = stringResource(R.string.config_install_requester),
                    value = data.installRequester,
                    onValueChange = { dispatch(EditViewAction.ChangeDataInstallRequester(it)) },
                )
            }
            CouiRowDivider()

            // 声明安装器
            InstallerMode.entries.forEach { mode ->
                CouiRadioTrailingItem(
                    title = stringResource(installerModeLabelRes(mode)),
                    icon = AppIcons.InstallSource,
                    summary = if (mode == InstallerMode.Self) {
                        stringResource(
                            state.dhizukuAwareDescriptionRes(R.string.config_declare_installer_desc),
                        )
                    } else if (mode == InstallerMode.Custom) {
                        stringResource(R.string.config_installer_mode_custom)
                    } else {
                        null
                    },
                    selected = data.installerMode == mode,
                    enabled = !isDhizuku,
                    onClick = { dispatch(EditViewAction.ChangeDataInstallerMode(mode)) },
                )
                CouiRowDivider()
            }
            if (data.installerMode == InstallerMode.Custom && !isDhizuku) {
                CouiRowDivider()
                CouiEditableItem(
                    title = stringResource(R.string.config_installer),
                    value = data.installer,
                    onValueChange = { dispatch(EditViewAction.ChangeDataInstaller(it)) },
                )
            }
            CouiRowDivider()

            // 手动 dexopt
            CouiSwitchItem(
                title = stringResource(R.string.config_manual_dexopt),
                icon = AppIcons.AutoFixHigh,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(R.string.config_manual_dexopt_desc),
                ),
                checked = data.enableManualDexopt,
                enabled = !isDhizuku,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataEnableManualDexopt(it)) },
            )
            if (data.enableManualDexopt && !isDhizuku) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_force_dexopt),
                    icon = AppIcons.AutoFixHigh,
                    summary = stringResource(R.string.config_force_dexopt_desc),
                    checked = data.forceDexopt,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataForceDexopt(it)) },
                )
                DexoptMode.entries.forEach { mode ->
                    CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = stringResource(dexoptModeLabelRes(mode)),
                        icon = AppIcons.AutoFixHigh,
                        selected = data.dexoptMode == mode,
                        onClick = { dispatch(EditViewAction.ChangeDataDexoptMode(mode)) },
                    )
                }
            }
            CouiRowDivider()

            CouiSwitchItem(
                title = stringResource(R.string.config_auto_delete),
                icon = AppIcons.Delete,
                summary = stringResource(R.string.config_auto_delete_desc),
                checked = data.autoDelete,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataAutoDelete(it)) },
            )
            if (data.autoDelete) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_auto_delete_zip),
                    icon = AppIcons.Delete,
                    summary = stringResource(R.string.config_auto_delete_zip_desc),
                    checked = data.autoDeleteZip,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataZipAutoDelete(it)) },
                )
            }
            CouiRowDivider()

            CouiSwitchItem(
                title = stringResource(R.string.config_display_sdk_version),
                icon = AppIcons.Info,
                summary = stringResource(R.string.config_display_sdk_version_desc),
                checked = data.displaySdk,
                onCheckedChange = { dispatch(EditViewAction.ChangeDisplaySdk(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_display_size),
                icon = AppIcons.ShowSize,
                summary = stringResource(R.string.config_display_size_desc),
                checked = data.displaySize,
                onCheckedChange = { dispatch(EditViewAction.ChangeDisplaySize(it)) },
            )
        }

        // --- 安装选项 ---
        Group(title = stringResource(R.string.config_label_install_options)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_all_users),
                icon = AppIcons.InstallForAllUsers,
                summary = stringResource(R.string.config_all_users_desc),
                checked = data.forAllUser,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataForAllUser(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_allow_test),
                icon = AppIcons.BugReport,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(R.string.config_allow_test_desc),
                ),
                checked = data.allowTestOnly,
                enabled = !isDhizuku,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowTestOnly(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_allow_downgrade),
                icon = AppIcons.InstallAllowDowngrade,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(R.string.config_allow_downgrade_desc),
                ),
                checked = data.allowDowngrade,
                enabled = !isDhizuku,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowDowngrade(it)) },
            )
            if (isAtLeastUpsideDownCake) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_bypass_low_target_sdk),
                    icon = AppIcons.InstallBypassLowTargetSdk,
                    summary = stringResource(
                        state.dhizukuAwareDescriptionRes(R.string.config_bypass_low_target_sdk_desc),
                    ),
                    checked = data.bypassLowTargetSdk,
                    enabled = !isDhizuku,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataBypassLowTargetSdk(it)) },
                )
            }
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_grant_all_permissions),
                icon = AppIcons.InstallAllowAllRequestedPermissions,
                summary = stringResource(
                    state.dhizukuAwareDescriptionRes(R.string.config_grant_all_permissions_desc),
                ),
                checked = data.allowAllRequestedPermissions,
                enabled = !isDhizuku,
                onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowAllRequestedPermissions(it)) },
            )
            if (isAtLeastUpsideDownCake) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_request_update_ownership),
                    icon = AppIcons.InstallRequestUpdateOwnership,
                    summary = stringResource(
                        state.dhizukuAwareDescriptionRes(R.string.config_request_update_ownership_desc),
                    ),
                    checked = data.requestUpdateOwnership,
                    enabled = !isDhizuku,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataRequestUpdateOwnership(it)) },
                )
            }
        }

        // --- 偏好 ---
        Group(title = stringResource(R.string.config_label_preferences)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_split_choose_all),
                icon = AppIcons.InstallSplitChooseAll,
                summary = stringResource(R.string.config_split_choose_all_desc),
                checked = data.splitChooseAll,
                onCheckedChange = { dispatch(EditViewAction.ChangeSplitChooseAll(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.config_apk_choose_all),
                icon = AppIcons.InstallApkChooseAll,
                summary = stringResource(R.string.config_apk_choose_all_desc),
                checked = data.apkChooseAll,
                onCheckedChange = { dispatch(EditViewAction.ChangeApkChooseAll(it)) },
            )
            if (state.checkAppSignature) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_allow_sig_mismatch),
                    icon = AppIcons.InstallAllowSigMismatch,
                    summary = stringResource(R.string.config_allow_sig_mismatch_desc),
                    checked = !data.allowSigMismatch,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowSigMismatch(!it)) },
                )
                CouiRowDivider()
                val sigUnknownSummary = buildString {
                    append(stringResource(R.string.config_allow_sig_unknown_desc))
                    if (state.allowInternetAccess) {
                        append('\n')
                        append(stringResource(R.string.config_allow_sig_unknown_http_lightweight_desc))
                    }
                }
                CouiSwitchItem(
                    title = stringResource(R.string.config_allow_sig_unknown),
                    icon = AppIcons.InstallAllowSigUnknown,
                    summary = sigUnknownSummary,
                    checked = !data.allowSigUnknown,
                    onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowSigUnknown(!it)) },
                )
            }
        }

        // --- 删除 ---
        if (id != null) {
            Group {
                CouiBaseItem(
                    title = stringResource(R.string.delete),
                    icon = AppIcons.Delete,
                    summary = if (deletable) null else stringResource(R.string.config_global_default),
                    enabled = deletable,
                    onClick = { showDeleteDialog = true },
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@StringRes
private fun installModeLabelRes(mode: InstallMode): Int = when (mode) {
    InstallMode.Dialog -> R.string.config_install_mode_dialog
    InstallMode.AutoDialog -> R.string.config_install_mode_auto_dialog
    InstallMode.Notification -> R.string.config_install_mode_notification
    InstallMode.AutoNotification -> R.string.config_install_mode_auto_notification
    InstallMode.Ignore -> R.string.config_install_mode_ignore
}

@StringRes
private fun toastModeLabelRes(mode: ToastMode): Int = when (mode) {
    ToastMode.Disable -> R.string.config_toast_mode_disable
    ToastMode.BackgroundOnly -> R.string.config_toast_mode_background_only
    ToastMode.Always -> R.string.config_toast_mode_always
}

@StringRes
private fun installReasonLabelRes(reason: InstallReason): Int = when (reason) {
    InstallReason.UNKNOWN -> R.string.config_install_reason_unknown
    InstallReason.POLICY -> R.string.config_install_reason_policy
    InstallReason.DEVICE_RESTORE -> R.string.config_install_reason_device_restore
    InstallReason.DEVICE_SETUP -> R.string.config_install_reason_device_setup
    InstallReason.USER -> R.string.config_install_reason_user
}

@StringRes
private fun packageSourceLabelRes(source: PackageSource): Int = when (source) {
    PackageSource.UNSPECIFIED -> R.string.config_package_source_unspecified
    PackageSource.OTHER -> R.string.config_package_source_other
    PackageSource.STORE -> R.string.config_package_source_store
    PackageSource.LOCAL_FILE -> R.string.config_package_source_local_file
    PackageSource.DOWNLOADED_FILE -> R.string.config_package_source_downloaded_file
}

@StringRes
private fun installRequesterModeLabelRes(mode: InstallRequesterMode): Int = when (mode) {
    InstallRequesterMode.Disable -> R.string.config_install_requester_mode_disable
    InstallRequesterMode.Initiator -> R.string.config_installer_mode_initiator
    InstallRequesterMode.Custom -> R.string.config_installer_mode_custom
}

@StringRes
private fun installerModeLabelRes(mode: InstallerMode): Int = when (mode) {
    InstallerMode.Self -> R.string.config_installer_mode_self
    InstallerMode.Initiator -> R.string.config_installer_mode_initiator
    InstallerMode.Custom -> R.string.config_installer_mode_custom
}

@StringRes
private fun dexoptModeLabelRes(mode: DexoptMode): Int = when (mode) {
    DexoptMode.Verify -> R.string.config_dexopt_mode_verify
    DexoptMode.SpeedProfile -> R.string.config_dexopt_mode_speed_profile
    DexoptMode.Speed -> R.string.config_dexopt_mode_speed
    DexoptMode.Everything -> R.string.config_dexopt_mode_everything
}