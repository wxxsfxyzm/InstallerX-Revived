// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.home.installer

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiConfirmDialog
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.coui.widgets.CouiTipCard
import com.rosan.installer.ui.page.main.settings.home.HomePageViewAction
import com.rosan.installer.ui.page.main.settings.home.HomePageViewEvent
import com.rosan.installer.ui.page.main.settings.home.HomePageViewModel
import com.rosan.installer.ui.page.main.widget.util.OnLifecycleEvent
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel

/** COUI 版默认安装器页，复用 [HomePageViewModel]。 */
@Composable
fun CouiDefaultInstallerPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val viewModel: HomePageViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    var errorDialog by remember { mutableStateOf<HomePageViewEvent.ShowDefaultInstallerErrorDetail?>(null) }

    OnLifecycleEvent(event = Lifecycle.Event.ON_RESUME) {
        viewModel.dispatch(HomePageViewAction.RefreshActivateStatus)
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is HomePageViewEvent.ShowDefaultInstallerResult -> context.toast(event.messageResId)
                is HomePageViewEvent.ShowDefaultInstallerErrorDetail -> errorDialog = event
            }
        }
    }

    errorDialog?.let { info ->

        CouiConfirmDialog(
            title = stringResource(info.titleResId),
            message = info.exception.message ?: info.exception.toString(),
            confirmText = stringResource(R.string.confirm),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                errorDialog = null
                viewModel.dispatch(info.retryAction)
            },
            onDismiss = { errorDialog = null },
        )
    }

    CouiPageScaffold(
        title = stringResource(R.string.default_installer),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        when {
            uiState.isSystemApp -> CouiTipCard(
                title = stringResource(R.string.default_installer),
                summary = stringResource(R.string.config_authorizer_none_system_app_tips),
            )

            uiState.globalAuthorizer == Authorizer.None -> CouiTipCard(
                title = stringResource(R.string.default_installer),
                summary = stringResource(R.string.config_authorizer_none_tips),
            )

            else -> CouiTipCard(
                title = stringResource(R.string.priv_page_what_is_this_title),
                summary = stringResource(R.string.working_status_default_installer_tip),
            )
        }

        val defaultInstallerActionsEnabled =
            uiState.globalAuthorizer != Authorizer.None && !uiState.userSetLSPosedActive

        Group(title = stringResource(R.string.basic)) {
            CouiBaseItem(
                title = stringResource(R.string.lock_default_installer),
                icon = AppIcons.LockDefault,
                summary = stringResource(R.string.lock_default_installer_desc),
                enabled = defaultInstallerActionsEnabled,
                onClick = {
                    viewModel.dispatch(HomePageViewAction.SetDefaultInstaller(lock = true))
                },
            )
            CouiRowDivider()
            CouiBaseItem(
                title = stringResource(R.string.unlock_default_installer),
                icon = AppIcons.UnlockDefault,
                summary = stringResource(R.string.unlock_default_installer_desc),
                enabled = defaultInstallerActionsEnabled,
                onClick = {
                    viewModel.dispatch(HomePageViewAction.SetDefaultInstaller(lock = false))
                },
            )
        }

        if (!uiState.isSystemApp) {
            Group(title = stringResource(R.string.advanced)) {
                CouiSwitchItem(
                    title = stringResource(R.string.setting_lsposed_module_title),
                    icon = AppIcons.LSPosed,
                    summary = stringResource(R.string.setting_lsposed_module_desc),
                    checked = uiState.userSetLSPosedActive,
                    onCheckedChange = {
                        viewModel.dispatch(HomePageViewAction.ChangeUserSetLSPosedActive(it))
                    },
                )
            }

            CouiTipCard(
                title = stringResource(R.string.home_label_lsp_link),
                summary = stringResource(R.string.home_lsp_inxlocker_title),
                onClick = { uriHandler.openUri("https://github.com/Chimioo/InxLocker") },
            )
        }
    }
}