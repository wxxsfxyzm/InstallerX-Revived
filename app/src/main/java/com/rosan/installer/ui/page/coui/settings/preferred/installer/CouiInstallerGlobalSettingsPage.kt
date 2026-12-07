// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.installer

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.core.device.model.Manufacturer
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.domain.settings.model.app.NamedPackage
import com.rosan.installer.domain.settings.model.app.SharedUid
import com.rosan.installer.domain.settings.model.config.BiometricAuthMode
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiContentDialog
import com.rosan.installer.ui.page.coui.widgets.CouiEditableItem
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRoundIconButton
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.installer.InstallerSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.installer.InstallerSettingsViewModel
import org.koin.androidx.compose.koinViewModel

/** COUI 版「安装器全局设置」页，复用 [InstallerSettingsViewModel] 的状态与动作。 */
@Composable
fun CouiInstallerGlobalSettingsPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel: InstallerSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    val biometricAvailable = remember {
        BiometricManager.from(context)
            .canAuthenticate(BIOMETRIC_WEAK or BIOMETRIC_STRONG or DEVICE_CREDENTIAL) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    var addTarget by remember { mutableStateOf<CouiManagedList?>(null) }

    CouiPageScaffold(
        title = stringResource(R.string.installer_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        // --- 全局安装器 ---
        Group(title = stringResource(R.string.installer_settings_global_installer)) {
            CouiBaseItem(
                title = stringResource(R.string.dialog_settings),
                icon = AppIcons.Dialog,
                summary = stringResource(R.string.dialog_settings_desc),
                onClick = { navigator.push(Route.DialogSettings) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.notification_settings),
                icon = AppIcons.Notification,
                summary = stringResource(R.string.notification_settings_desc),
                onClick = { navigator.push(Route.NotificationSettings) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.authorizer_customization),
                icon = AppIcons.Authorizer,
                summary = stringResource(R.string.authorizer_customization_desc),
                onClick = { navigator.push(Route.AuthorizerCust) },
            )
            if (biometricAvailable) {
                CouiRowDivider()
                BiometricAuthMode.entries.forEach { mode ->
                    CouiRadioTrailingItem(
                        title = couiBiometricModeLabel(mode),
                        icon = AppIcons.BiometricAuth,
                        summary = couiBiometricModeSummary(mode),
                        selected = uiState.installerRequireBiometricAuth == mode,
                        onClick = {
                            viewModel.dispatch(InstallerSettingsAction.ChangeBiometricAuth(mode))
                        },
                    )
                    CouiRowDivider()
                }
            }
        }

        // --- 签名校验 ---
        Group(title = stringResource(R.string.installer_settings_signature_check)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_check_app_signature),
                icon = AppIcons.InstallRequestUpdateOwnership,
                summary = stringResource(R.string.config_check_app_signature_desc),
                checked = uiState.checkAppSignature,
                onCheckedChange = {
                    viewModel.dispatch(InstallerSettingsAction.ChangeCheckAppSignature(it))
                },
            )
            if (uiState.checkAppSignature) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_check_source_stamp),
                    icon = AppIcons.Info,
                    summary = stringResource(R.string.config_check_source_stamp_desc),
                    checked = uiState.checkSourceStamp,
                    onCheckedChange = {
                        viewModel.dispatch(InstallerSettingsAction.ChangeCheckSourceStamp(it))
                    },
                )
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_show_signature_info_on_match),
                    icon = AppIcons.Info,
                    summary = stringResource(R.string.config_show_signature_info_on_match_desc),
                    checked = uiState.showSignatureInfoOnMatch,
                    onCheckedChange = {
                        viewModel.dispatch(InstallerSettingsAction.ChangeShowSignatureInfoOnMatch(it))
                    },
                )
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_show_signature_details),
                    icon = AppIcons.InstallAllowSigUnknown,
                    summary = stringResource(R.string.config_show_signature_details_desc),
                    checked = uiState.showSignatureDetails,
                    onCheckedChange = {
                        viewModel.dispatch(InstallerSettingsAction.ChangeShowSignatureDetails(it))
                    },
                )
            }
        }

        // --- Xposed 检测 ---
        Group(title = stringResource(R.string.installer_settings_xposed_detection)) {
            CouiSwitchItem(
                title = stringResource(R.string.config_detect_xposed_module),
                icon = AppIcons.Xposed,
                summary = stringResource(R.string.config_detect_xposed_module_desc),
                checked = uiState.detectXposedModule,
                onCheckedChange = {
                    viewModel.dispatch(InstallerSettingsAction.ChangeDetectXposedModule(it))
                },
            )
            if (uiState.detectXposedModule) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.config_quick_open_lsposed),
                    icon = AppIcons.LSPosed,
                    summary = stringResource(R.string.config_quick_open_lsposed_desc),
                    checked = uiState.quickOpenLSPosed,
                    onCheckedChange = {
                        viewModel.dispatch(InstallerSettingsAction.ChangeQuickOpenLSPosed(it))
                    },
                )
            }
        }

        // --- OPPO 相关 ---
        if (DeviceConfig.currentManufacturer == Manufacturer.OPPO ||
            DeviceConfig.currentManufacturer == Manufacturer.ONEPLUS
        ) {
            Group(title = stringResource(R.string.installer_oppo_related)) {
                CouiSwitchItem(
                    title = stringResource(R.string.installer_show_oem_special),
                    icon = AppIcons.OEMSpecial,
                    summary = stringResource(R.string.installer_show_oem_special_desc),
                    checked = uiState.showOPPOSpecial,
                    onCheckedChange = {
                        viewModel.dispatch(InstallerSettingsAction.ChangeShowOPPOSpecial(it))
                    },
                )
            }
        }

        // --- 安装来源预设 ---
        Group(title = stringResource(R.string.config_managed_installer_packages_title)) {
            if (uiState.managedInstallerPackages.isEmpty()) {
                CouiBaseItem(
                    title = stringResource(R.string.config_no_preset_install_sources),
                    enabled = false,
                )
                CouiRowDivider()
            } else {
                uiState.managedInstallerPackages.forEach { pkg ->
                    CouiBaseItem(
                        title = pkg.name,
                        icon = AppIcons.Android,
                        summary = pkg.packageName,
                        trailing = {
                            CouiRoundIconButton(
                                vector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete),
                                onClick = {
                                    viewModel.dispatch(
                                        InstallerSettingsAction.RemoveManagedInstallerPackage(pkg),
                                    )
                                },
                            )
                        },
                    )
                    CouiRowDivider()
                }
            }
            CouiBaseItem(
                title = stringResource(R.string.add),
                icon = AppIcons.Add,
                onClick = { addTarget = CouiManagedList.InstallerPackages },
            )
        }

        // --- 按包名禁止安装 ---
        Group(title = stringResource(R.string.config_managed_blacklist_by_package_name_title)) {
            if (uiState.managedBlacklistPackages.isEmpty()) {
                CouiBaseItem(title = stringResource(R.string.config_no_managed_blacklist), enabled = false)
                CouiRowDivider()
            } else {
                uiState.managedBlacklistPackages.forEach { pkg ->
                    CouiBaseItem(
                        title = pkg.name,
                        icon = AppIcons.Android,
                        summary = pkg.packageName,
                        trailing = {
                            CouiRoundIconButton(
                                vector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete),
                                onClick = {
                                    viewModel.dispatch(
                                        InstallerSettingsAction.RemoveManagedBlacklistPackage(pkg),
                                    )
                                },
                            )
                        },
                    )
                    CouiRowDivider()
                }
            }
            CouiBaseItem(
                title = stringResource(R.string.add),
                icon = AppIcons.Add,
                onClick = { addTarget = CouiManagedList.Blacklist },
            )
        }

        // --- 按 SharedUID 禁止安装 ---
        Group(title = stringResource(R.string.config_managed_blacklist_by_shared_user_id_title)) {
            if (uiState.managedSharedUserIdBlacklist.isEmpty()) {
                CouiBaseItem(
                    title = stringResource(R.string.config_no_managed_shared_user_id_blacklist),
                    enabled = false,
                )
                CouiRowDivider()
            } else {
                uiState.managedSharedUserIdBlacklist.forEach { uid ->
                    CouiBaseItem(
                        title = uid.uidName,
                        icon = AppIcons.BugReport,
                        summary = uid.uidValue.toString(),
                        trailing = {
                            CouiRoundIconButton(
                                vector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete),
                                onClick = {
                                    viewModel.dispatch(
                                        InstallerSettingsAction.RemoveManagedSharedUserIdBlacklist(uid),
                                    )
                                },
                            )
                        },
                    )
                    CouiRowDivider()
                }
            }
            CouiBaseItem(
                title = stringResource(R.string.add),
                icon = AppIcons.Add,
                onClick = { addTarget = CouiManagedList.SharedUids },
            )
        }

        // --- SharedUID 豁免应用 ---
        if (uiState.managedSharedUserIdBlacklist.isNotEmpty()) {
            Group(title = stringResource(R.string.config_no_managed_shared_user_id_exempted_packages)) {
                if (uiState.managedSharedUserIdExemptedPackages.isEmpty()) {
                    CouiBaseItem(
                        title = stringResource(R.string.config_no_managed_shared_user_id_exempted_packages),
                        enabled = false,
                    )
                    CouiRowDivider()
                } else {
                    uiState.managedSharedUserIdExemptedPackages.forEach { pkg ->
                        CouiBaseItem(
                            title = pkg.name,
                            icon = AppIcons.Android,
                            summary = pkg.packageName,
                            trailing = {
                                CouiRoundIconButton(
                                    vector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                    onClick = {
                                        viewModel.dispatch(
                                            InstallerSettingsAction.RemoveManagedSharedUserIdExemptedPackages(pkg),
                                        )
                                    },
                                )
                            },
                        )
                        CouiRowDivider()
                    }
                }
                CouiBaseItem(
                    title = stringResource(R.string.add),
                    icon = AppIcons.Add,
                    onClick = { addTarget = CouiManagedList.Exempted },
                )
            }
        }
    }

    addTarget?.let { target ->
        when (target) {
            CouiManagedList.SharedUids -> CouiAddSharedUidDialog(
                onDismiss = { addTarget = null },
                onConfirm = {
                    viewModel.dispatch(InstallerSettingsAction.AddManagedSharedUserIdBlacklist(it))
                    addTarget = null
                },
            )

            else -> CouiAddNamedPackageDialog(
                onDismiss = { addTarget = null },
                onConfirm = { pkg ->
                    when (target) {
                        CouiManagedList.InstallerPackages ->
                            viewModel.dispatch(InstallerSettingsAction.AddManagedInstallerPackage(pkg))

                        CouiManagedList.Blacklist ->
                            viewModel.dispatch(InstallerSettingsAction.AddManagedBlacklistPackage(pkg))

                        CouiManagedList.Exempted ->
                            viewModel.dispatch(InstallerSettingsAction.AddManagedSharedUserIdExemptedPackages(pkg))
                    }
                    addTarget = null
                },
            )
        }
    }
}

/** 当前要添加条目的集合。 */
private enum class CouiManagedList {
    InstallerPackages,
    Blacklist,
    SharedUids,
    Exempted,
}

@Composable
private fun CouiAddNamedPackageDialog(
    onDismiss: () -> Unit,
    onConfirm: (NamedPackage) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    val confirmEnabled = name.isNotBlank() && packageName.isNotBlank()


    CouiContentDialog(
        title = stringResource(R.string.config_add_new_package),
        confirmText = stringResource(R.string.confirm),
        dismissText = stringResource(R.string.cancel),
        confirmEnabled = confirmEnabled,
        onConfirm = { onConfirm(NamedPackage(name = name.trim(), packageName = packageName.trim())) },
        onDismiss = onDismiss,
    ) {
        CouiEditableItem(
            title = stringResource(R.string.config_name),
            value = name,
            onValueChange = { name = it },
        )
        CouiEditableItem(
            title = stringResource(R.string.config_package_name),
            value = packageName,
            onValueChange = { packageName = it },
        )
    }
}

@Composable
private fun CouiAddSharedUidDialog(
    onDismiss: () -> Unit,
    onConfirm: (SharedUid) -> Unit,
) {
    var uidName by remember { mutableStateOf("") }
    var uidValue by remember { mutableStateOf("") }
    val confirmEnabled = uidName.isNotBlank() && uidValue.toIntOrNull() != null


    CouiContentDialog(
        title = stringResource(R.string.config_add_new_shared_uid),
        confirmText = stringResource(R.string.confirm),
        dismissText = stringResource(R.string.cancel),
        confirmEnabled = confirmEnabled,
        onConfirm = {
            uidValue.toIntOrNull()?.let { value ->
                onConfirm(SharedUid(uidName = uidName.trim(), uidValue = value))
            }
        },
        onDismiss = onDismiss,
    ) {
        CouiEditableItem(
            title = stringResource(R.string.config_shared_uid_name),
            value = uidName,
            onValueChange = { uidName = it },
        )
        CouiEditableItem(
            title = stringResource(R.string.config_shared_uid_value),
            value = uidValue,
            onValueChange = { input -> uidValue = input.filter { it.isDigit() } },
        )
    }
}

@Composable
private fun couiBiometricModeLabel(mode: BiometricAuthMode): String = when (mode) {
    BiometricAuthMode.Disable -> stringResource(R.string.installer_biometric_auth_mode_disable)
    BiometricAuthMode.Enable -> stringResource(R.string.installer_biometric_auth_mode_enable)
    BiometricAuthMode.FollowConfig -> stringResource(R.string.installer_biometric_auth_mode_follow_config)
}

@Composable
private fun couiBiometricModeSummary(mode: BiometricAuthMode): String = when (mode) {
    BiometricAuthMode.Disable -> stringResource(R.string.installer_biometric_auth_mode_disable_desc)
    BiometricAuthMode.Enable -> stringResource(R.string.installer_biometric_auth_mode_enable_desc)
    BiometricAuthMode.FollowConfig -> stringResource(R.string.installer_biometric_auth_mode_follow_config_desc)
}