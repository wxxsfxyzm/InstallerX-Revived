// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.home.priv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiContentDialog
import com.rosan.installer.ui.page.coui.widgets.CouiInputDialog
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.home.HomePageViewAction
import com.rosan.installer.ui.page.main.settings.home.HomePageViewModel
import com.rosan.installer.ui.page.main.widget.util.OnLifecycleEvent
import org.koin.androidx.compose.koinViewModel

/** COUI 版授权方式页，复用 [HomePageViewModel]；5 种授权方式以单选行呈现。 */
@Composable
fun CouiPrivPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: HomePageViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    var showCustomizeDialog by remember { mutableStateOf(false) }
    var selectCustomizeOnConfirm by remember { mutableStateOf(false) }

    OnLifecycleEvent(event = Lifecycle.Event.ON_RESUME) {
        viewModel.dispatch(HomePageViewAction.RefreshActivateStatus)
    }

    if (showCustomizeDialog) {
        CouiCustomAuthorizerDialog(
            initialAuthorizer = uiState.customizeAuthorizer,
            onDismiss = {
                showCustomizeDialog = false
                selectCustomizeOnConfirm = false
            },
            onConfirm = { authorizer ->
                val customizeAuthorizer = authorizer.trim()
                if (customizeAuthorizer.isBlank()) {
                    showCustomizeDialog = false
                    selectCustomizeOnConfirm = false
                } else {
                    showCustomizeDialog = false
                    if (selectCustomizeOnConfirm) {
                        viewModel.dispatch(HomePageViewAction.EnableCustomizeAuthorizer(customizeAuthorizer))
                    } else {
                        viewModel.dispatch(HomePageViewAction.ChangeCustomizeAuthorizer(customizeAuthorizer))
                    }
                    selectCustomizeOnConfirm = false
                }
            },
        )
    }

    CouiPageScaffold(
        title = stringResource(R.string.home_stat_authorizers),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        Group(title = stringResource(R.string.config_authorizer)) {
            CouiRadioTrailingItem(
                title = if (uiState.isSystemApp) {
                    stringResource(R.string.working_status_system_installer)
                } else {
                    stringResource(R.string.config_authorizer_none)
                },
                summary = when {
                    !uiState.isSessionInstallSupported -> stringResource(R.string.unavailable)
                    uiState.isSystemApp -> stringResource(R.string.working_status_system_installer_desc)
                    else -> stringResource(R.string.working_status_none_authorizer_desc)
                },
                selected = uiState.globalAuthorizer == Authorizer.None,
                icon = AppIcons.None,
                enabled = uiState.isSessionInstallSupported,
                onClick = {
                    viewModel.dispatch(HomePageViewAction.ChangeAuthorizer(Authorizer.None))
                },
            )
            CouiRowDivider()
            CouiRadioTrailingItem(
                title = stringResource(R.string.config_authorizer_root),
                summary = if (uiState.rootMode != RootMode.None) {
                    stringResource(R.string.available) + " (${uiState.rootMode.name})"
                } else {
                    stringResource(R.string.unavailable)
                },
                selected = uiState.globalAuthorizer == Authorizer.Root,
                icon = AppIcons.Root,
                onClick = {
                    viewModel.dispatch(HomePageViewAction.ChangeAuthorizer(Authorizer.Root))
                },
            )
            CouiRowDivider()
            CouiRadioTrailingItem(
                title = stringResource(R.string.config_authorizer_shizuku),
                summary = when {
                    uiState.shizukuAuthorized ->
                        stringResource(R.string.activate) + " (${uiState.shizukuMode.desc})"

                    uiState.shizukuAvailable -> stringResource(R.string.shizuku_not_authorized)
                    else -> stringResource(R.string.shizuku_not_available)
                },
                selected = uiState.globalAuthorizer == Authorizer.Shizuku,
                icon = ImageVector.vectorResource(R.drawable.ic_shizuku),
                onClick = {
                    viewModel.dispatch(HomePageViewAction.ChangeAuthorizer(Authorizer.Shizuku))
                },
            )
            CouiRowDivider()
            CouiRadioTrailingItem(
                title = stringResource(R.string.config_authorizer_dhizuku),
                summary = when {
                    uiState.dhizukuAuthorized -> stringResource(R.string.activate)
                    uiState.dhizukuAvailable -> stringResource(R.string.dhizuku_not_authorized)
                    else -> stringResource(R.string.dhizuku_not_available)
                },
                selected = uiState.globalAuthorizer == Authorizer.Dhizuku,
                icon = AppIcons.InstallAllowRestrictedPermissions,
                onClick = {
                    viewModel.dispatch(HomePageViewAction.ChangeAuthorizer(Authorizer.Dhizuku))
                },
            )
            CouiRowDivider()
            CouiRadioTrailingItem(
                title = stringResource(R.string.config_authorizer_customize),
                summary = uiState.customizeAuthorizer.ifBlank {
                    stringResource(R.string.config_authorizer_customize)
                },
                selected = uiState.globalAuthorizer == Authorizer.Customize,
                icon = AppIcons.Customize,
                onClick = {
                    if (uiState.globalAuthorizer == Authorizer.Customize) {
                        selectCustomizeOnConfirm = false
                        showCustomizeDialog = true
                    } else if (uiState.customizeAuthorizer.isBlank()) {
                        selectCustomizeOnConfirm = true
                        showCustomizeDialog = true
                    } else {
                        viewModel.dispatch(HomePageViewAction.ChangeAuthorizer(Authorizer.Customize))
                    }
                },
            )
        }

        CouiTipCard(
            title = stringResource(R.string.priv_page_what_is_this_title),
            summary = stringResource(R.string.priv_page_what_is_this_desc),
        )
        CouiTipCard(
            title = stringResource(R.string.priv_page_notice_title),
            summary = stringResource(R.string.priv_page_notice_desc),
        )
    }
}

@Composable
private fun CouiCustomAuthorizerDialog(
    initialAuthorizer: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var command by remember { mutableStateOf(initialAuthorizer) }


    // 单字段输入走 COUI 官方 InputDialog（底部弹层 + 官方输入框材质 + 清空按钮）
    CouiInputDialog(
        title = stringResource(R.string.config_authorizer_customize),
        message = stringResource(R.string.config_authorizer_command_desc, ""),
        value = androidx.compose.ui.text.input.TextFieldValue(command),
        onValueChange = { command = it.text },
        placeholder = "am start",
        confirmText = stringResource(R.string.confirm),
        dismissText = stringResource(R.string.cancel),
        confirmEnabled = command.isNotBlank(),
        onConfirm = { onConfirm(command) },
        onDismiss = onDismiss,
    )
}