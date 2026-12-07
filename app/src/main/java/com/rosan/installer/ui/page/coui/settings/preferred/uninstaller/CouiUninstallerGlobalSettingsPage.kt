// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.uninstaller

import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.rosan.installer.R
import com.rosan.installer.core.bitmask.hasFlag
import com.rosan.installer.domain.engine.model.install.UninstallFlags
import com.rosan.installer.ui.activity.UninstallerActivity
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.preferred.uninstaller.UninstallerSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.uninstaller.UninstallerSettingsEvent
import com.rosan.installer.ui.page.main.settings.preferred.uninstaller.UninstallerSettingsViewModel
import com.rosan.installer.ui.page.main.widget.dialog.UninstallPackageDialog
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel

/** COUI 版「卸载器全局设置」页，复用 [UninstallerSettingsViewModel]。 */
@Composable
fun CouiUninstallerGlobalSettingsPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel: UninstallerSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    var showUninstallInputDialog by remember { mutableStateOf(false) }

    val biometricAvailable = remember {
        BiometricManager.from(context)
            .canAuthenticate(BIOMETRIC_WEAK or BIOMETRIC_STRONG or DEVICE_CREDENTIAL) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UninstallerSettingsEvent.ShowMessage -> context.toast(event.resId)
            }
        }
    }

    if (showUninstallInputDialog) {
        UninstallPackageDialog(
            onDismiss = { showUninstallInputDialog = false },
            onConfirm = { packageName ->
                showUninstallInputDialog = false
                val intent = Intent(context, UninstallerActivity::class.java).apply {
                    putExtra("package_name", packageName)
                }
                context.startActivity(intent)
            },
        )
    }

    CouiPageScaffold(
        title = stringResource(R.string.uninstaller_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        CouiTipCard(
            title = stringResource(R.string.uninstaller_settings),
            summary = stringResource(R.string.uninstall_authorizer_tip),
        )

        Group(title = stringResource(R.string.global)) {
            CouiSwitchItem(
                title = stringResource(R.string.uninstall_keep_data),
                icon = AppIcons.Save,
                summary = stringResource(R.string.uninstall_keep_data_desc),
                checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_KEEP_DATA),
                onCheckedChange = {
                    viewModel.dispatch(
                        UninstallerSettingsAction.ToggleGlobalUninstallFlag(
                            UninstallFlags.DELETE_KEEP_DATA,
                            it,
                        ),
                    )
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.uninstall_all_users),
                icon = AppIcons.InstallForAllUsers,
                summary = stringResource(R.string.uninstall_all_users_desc),
                checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_ALL_USERS),
                onCheckedChange = {
                    viewModel.dispatch(
                        UninstallerSettingsAction.ToggleGlobalUninstallFlag(
                            UninstallFlags.DELETE_ALL_USERS,
                            it,
                        ),
                    )
                },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.uninstall_delete_system_app),
                icon = AppIcons.BugReport,
                summary = stringResource(R.string.uninstall_delete_system_app_desc),
                checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_SYSTEM_APP),
                onCheckedChange = {
                    viewModel.dispatch(
                        UninstallerSettingsAction.ToggleGlobalUninstallFlag(
                            UninstallFlags.DELETE_SYSTEM_APP,
                            it,
                        ),
                    )
                },
            )
            if (biometricAvailable) {
                CouiRowDivider()
                CouiSwitchItem(
                    title = stringResource(R.string.uninstaller_settings_require_biometric_auth),
                    icon = AppIcons.BiometricAuth,
                    summary = stringResource(R.string.uninstaller_settings_require_biometric_auth_desc),
                    checked = uiState.uninstallerRequireBiometricAuth,
                    onCheckedChange = {
                        viewModel.dispatch(UninstallerSettingsAction.ChangeBiometricAuth(it))
                    },
                )
            }
        }

        Group(title = stringResource(R.string.uninstall_call_uninstaller)) {
            CouiBaseItem(
                title = stringResource(R.string.uninstall_call_uninstaller_manually),
                icon = AppIcons.Delete,
                summary = stringResource(R.string.uninstall_call_uninstaller_manually_desc),
                onClick = { showUninstallInputDialog = true },
            )
        }
    }
}