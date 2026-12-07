// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.rosan.installer.R
import com.rosan.installer.core.device.model.Level
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.PreferredViewAction
import com.rosan.installer.ui.page.main.settings.preferred.PreferredViewModel
import com.rosan.installer.ui.page.main.widget.util.OnLifecycleEvent
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel

/** COUI 偏好设置页，分组与动作复用 PreferredViewModel。 */
@Composable
fun CouiPreferredPage(
    viewModel: PreferredViewModel = koinViewModel(),
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is com.rosan.installer.ui.page.main.settings.preferred.PreferredViewEvent.ShowBackupMessage ->
                    context.toast(event.messageResId)

                is com.rosan.installer.ui.page.main.settings.preferred.PreferredViewEvent.ShowBackupError ->
                    context.toast(event.titleResId)

                else -> Unit
            }
        }
    }

    OnLifecycleEvent(event = Lifecycle.Event.ON_RESUME) {
        viewModel.dispatch(PreferredViewAction.RefreshIgnoreBatteryOptimizationStatus)
    }

    val revLevel = when (AppConfig.LEVEL) {
        Level.STABLE -> stringResource(R.string.stable)
        Level.PREVIEW -> stringResource(R.string.preview)
        Level.UNSTABLE -> stringResource(R.string.unstable)
    }

    CouiPageScaffold(title = stringResource(R.string.preferred), scroll = scroll) {
        Column(Modifier.fillMaxWidth()) {
        Group(title = stringResource(R.string.personalization)) {
            CouiBaseItem(
                title = stringResource(R.string.theme_settings),
                icon = AppIcons.Theme,
                summary = stringResource(R.string.theme_settings_desc),
                onClick = { navigator.push(Route.Theme) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.installer_settings),
                icon = AppIcons.InstallMode,
                summary = stringResource(R.string.installer_settings_desc),
                onClick = { navigator.push(Route.InstallerGlobal) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.uninstaller_settings),
                icon = AppIcons.Delete,
                summary = stringResource(R.string.uninstaller_settings_desc),
                onClick = { navigator.push(Route.UninstallerGlobal) },
            )
        }
        Spacer(Modifier.height(12.dp))
        Group(title = stringResource(R.string.basic)) {
            CouiSwitchItem(
                title = stringResource(R.string.network_settings),
                icon = AppIcons.Network,
                summary = stringResource(R.string.network_settings_internet_access_enabled_desc),
                checked = uiState.allowInternetAccess,
                onCheckedChange = { viewModel.dispatch(PreferredViewAction.ChangeInternetAccess(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.disable_adb_install_verify),
                icon = AppIcons.DisableAdbVerify,
                summary = stringResource(R.string.disable_adb_install_verify_desc),
                checked = uiState.adbVerifyEnabled,
                onCheckedChange = { viewModel.dispatch(PreferredViewAction.SetAdbVerifyEnabledState(it)) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.ignore_battery_optimizations),
                icon = AppIcons.BatteryOptimization,
                summary = stringResource(R.string.ignore_battery_optimizations_desc),
                checked = uiState.isIgnoringBatteryOptimizations,
                enabled = !uiState.isIgnoringBatteryOptimizations,
                onCheckedChange = { viewModel.dispatch(PreferredViewAction.RequestIgnoreBatteryOptimization) },
            )
            CouiRowDivider()
            CouiSwitchItem(
                title = stringResource(R.string.theme_settings_hide_launcher_icon),
                icon = AppIcons.Launcher,
                summary = stringResource(R.string.theme_settings_hide_launcher_icon_desc),
                checked = !uiState.showLauncherIcon,
                onCheckedChange = { hide ->
                    viewModel.dispatch(PreferredViewAction.ChangeShowLauncherIcon(!hide))
                },
            )
        }
        Spacer(Modifier.height(12.dp))
        Group(title = stringResource(R.string.backup_settings)) {
            CouiBaseItem(
                title = stringResource(R.string.backup_settings_export),
                icon = AppIcons.Save,
                summary = stringResource(R.string.backup_settings_export_desc),
                enabled = !uiState.backupBusy,
                onClick = { viewModel.dispatch(PreferredViewAction.RequestExportBackup) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.backup_settings_restore),
                icon = AppIcons.Download,
                summary = stringResource(R.string.backup_settings_restore_desc),
                enabled = !uiState.backupBusy,
                onClick = { /* 由 ActivityResultContracts.OpenDocument 处理，见事件流 */ },
            )
        }
        Spacer(Modifier.height(12.dp))
        Group(title = stringResource(R.string.other)) {
            CouiBaseItem(
                title = stringResource(R.string.lab),
                icon = AppIcons.Lab,
                summary = stringResource(R.string.lab_desc),
                onClick = { navigator.push(Route.Lab) },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.about_detail),
                icon = AppIcons.Info,
                summary = if (uiState.hasUpdate) {
                    stringResource(R.string.update_available, uiState.remoteVersion)
                } else {
                    "$revLevel ${AppConfig.VERSION_NAME}"
                },
                onClick = { navigator.push(Route.About) },
            )
        }
        Spacer(Modifier.height(24.dp))
        }
    }
}

