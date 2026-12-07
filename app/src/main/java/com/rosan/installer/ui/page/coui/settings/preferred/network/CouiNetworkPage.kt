// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.page.coui.settings.preferred.network

import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.layout.Group
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.config.NetworkSourceMode
import com.rosan.installer.domain.settings.model.preferences.GithubUpdateChannel
import com.rosan.installer.domain.settings.model.preferences.HttpProfile
import com.rosan.installer.domain.settings.model.preferences.NetworkAppNameSource
import com.rosan.installer.ui.icons.AppIcons
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.page.coui.widgets.CouiBackButton
import com.rosan.installer.ui.page.coui.widgets.CouiConfirmDialog
import com.rosan.installer.ui.page.coui.widgets.CouiBaseItem
import com.rosan.installer.ui.page.coui.widgets.CouiPageScaffold
import com.rosan.installer.ui.page.coui.widgets.CouiRadioTrailingItem
import com.rosan.installer.ui.page.coui.widgets.CouiRowDivider
import com.rosan.installer.ui.page.coui.widgets.CouiSwitchItem
import com.rosan.installer.ui.page.main.settings.preferred.network.NetworkSettingsAction
import com.rosan.installer.ui.page.main.settings.preferred.network.NetworkSettingsViewModel
import com.rosan.installer.ui.page.main.widget.dialog.CustomGithubProxyUrlDialog
import org.koin.androidx.compose.koinViewModel

/** COUI 版网络设置页，复用 [NetworkSettingsViewModel]。 */
@Composable
fun CouiNetworkPage(useBlur: Boolean) {
    val navigator = LocalNavigator.current
    val viewModel: NetworkSettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()

    var pendingNetworkSourceMode by remember { mutableStateOf<NetworkSourceMode?>(null) }
    var showCustomProxyDialog by remember { mutableStateOf(false) }
    var exitAfterInternetDisable by remember { mutableStateOf(false) }

    LaunchedEffect(exitAfterInternetDisable, uiState.allowInternetAccess) {
        if (exitAfterInternetDisable && !uiState.allowInternetAccess) {
            navigator.pop()
        }
    }

    pendingNetworkSourceMode?.let { mode ->

        CouiConfirmDialog(
            title = stringResource(R.string.network_source_mode_warning_title),
            message = stringResource(R.string.network_source_mode_warning_desc),
            confirmText = stringResource(R.string.confirm),
            dismissText = stringResource(R.string.cancel),
            onConfirm = {
                pendingNetworkSourceMode = null
                viewModel.dispatch(NetworkSettingsAction.ConfirmNetworkSourceMode(mode))
            },
            onDismiss = { pendingNetworkSourceMode = null },
        )
    }

    if (showCustomProxyDialog) {
        CustomGithubProxyUrlDialog(
            initialUrl = uiState.customGithubProxyUrl,
            onDismiss = {
                showCustomProxyDialog = false
                if (uiState.customGithubProxyUrl.isEmpty()) {
                    viewModel.dispatch(
                        NetworkSettingsAction.ChangeGithubUpdateChannel(GithubUpdateChannel.OFFICIAL),
                    )
                }
            },
            onConfirm = { url ->
                showCustomProxyDialog = false
                viewModel.dispatch(NetworkSettingsAction.ChangeCustomGithubProxyUrl(url))
                if (url.isEmpty()) {
                    viewModel.dispatch(
                        NetworkSettingsAction.ChangeGithubUpdateChannel(GithubUpdateChannel.OFFICIAL),
                    )
                }
            },
        )
    }

    CouiPageScaffold(
        title = stringResource(R.string.network_settings),
        scroll = scroll,
        navigationIcon = { CouiBackButton { navigator.pop() } },
    ) {
        Group(title = stringResource(R.string.network_settings)) {
            CouiSwitchItem(
                title = stringResource(R.string.network_access),
                icon = AppIcons.Network,
                summary = stringResource(
                    if (uiState.allowInternetAccess) {
                        R.string.network_settings_internet_access_enabled_desc
                    } else {
                        R.string.network_settings_internet_access_disabled_desc
                    },
                ),
                checked = uiState.allowInternetAccess,
                onCheckedChange = { enabled ->
                    if (!enabled) exitAfterInternetDisable = true
                    viewModel.dispatch(NetworkSettingsAction.ChangeInternetAccess(enabled))
                },
            )
        }

        if (uiState.allowInternetAccess) {
            Group(title = stringResource(R.string.internet_access_enabled)) {
                NetworkSourceMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = couiNetworkSourceModeLabel(mode),
                        icon = AppIcons.NetworkSource,
                        summary = couiNetworkSourceModeSummary(mode),
                        selected = uiState.networkSourceMode == mode,
                        onClick = {
                            if (mode != NetworkSourceMode.Cache &&
                                !uiState.networkSourceModeWarningAcknowledged
                            ) {
                                pendingNetworkSourceMode = mode
                            } else {
                                viewModel.dispatch(NetworkSettingsAction.ChangeNetworkSourceMode(mode))
                            }
                        },
                    )
                }

                if (uiState.networkSourceMode == NetworkSourceMode.Automatic) {
                    CouiRowDivider()
                    NetworkAppNameSource.entries.forEachIndexed { index, source ->
                        if (index > 0) CouiRowDivider()
                        CouiRadioTrailingItem(
                            title = couiAppNameSourceLabel(source),
                            icon = AppIcons.Info,
                            summary = couiAppNameSourceSummary(source),
                            selected = uiState.networkAppNameSource == source,
                            onClick = {
                                viewModel.dispatch(NetworkSettingsAction.ChangeAppNameSource(source))
                            },
                        )
                    }
                    CouiRowDivider()
                    CouiSwitchItem(
                        title = stringResource(R.string.network_load_app_icon),
                        icon = AppIcons.LoadAppIcon,
                        summary = stringResource(R.string.network_load_app_icon_desc),
                        checked = uiState.networkLoadAppIcon,
                        onCheckedChange = {
                            viewModel.dispatch(NetworkSettingsAction.ChangeLoadAppIcon(it))
                        },
                    )
                }

                CouiRowDivider()
                HttpProfile.entries.forEachIndexed { index, profile ->
                    if (index > 0) CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = couiHttpProfileLabel(profile),
                        icon = AppIcons.Bypass,
                        selected = uiState.httpProfile == profile,
                        onClick = {
                            viewModel.dispatch(NetworkSettingsAction.ChangeHttpProfile(profile))
                        },
                    )
                }

                CouiRowDivider()
                GithubUpdateChannel.entries.forEachIndexed { index, channel ->
                    if (index > 0) CouiRowDivider()
                    CouiRadioTrailingItem(
                        title = couiGithubChannelLabel(channel),
                        icon = AppIcons.UpdateChannel,
                        summary = if (channel == GithubUpdateChannel.CUSTOM) {
                            uiState.customGithubProxyUrl.ifBlank {
                                stringResource(R.string.lab_update_github_proxy_custom)
                            }
                        } else {
                            null
                        },
                        selected = uiState.githubUpdateChannel == channel,
                        onClick = {
                            viewModel.dispatch(NetworkSettingsAction.ChangeGithubUpdateChannel(channel))
                            if (channel == GithubUpdateChannel.CUSTOM) {
                                showCustomProxyDialog = true
                            }
                        },
                    )
                }
                if (uiState.githubUpdateChannel == GithubUpdateChannel.CUSTOM) {
                    CouiRowDivider()
                    CouiBaseItem(
                        title = stringResource(R.string.lab_update_github_proxy_url),
                        icon = AppIcons.Edit,
                        summary = uiState.customGithubProxyUrl.ifBlank {
                            stringResource(R.string.lab_update_github_proxy_custom)
                        },
                        onClick = { showCustomProxyDialog = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun couiNetworkSourceModeLabel(mode: NetworkSourceMode): String = when (mode) {
    NetworkSourceMode.Cache -> stringResource(R.string.config_network_source_cache)
    NetworkSourceMode.Automatic -> stringResource(R.string.config_network_source_smart)
    NetworkSourceMode.StreamOnly -> stringResource(R.string.config_network_source_low_storage)
}

@Composable
private fun couiNetworkSourceModeSummary(mode: NetworkSourceMode): String = when (mode) {
    NetworkSourceMode.Cache -> stringResource(R.string.config_network_source_cache_desc)
    NetworkSourceMode.Automatic -> stringResource(R.string.config_network_source_smart_desc)
    NetworkSourceMode.StreamOnly -> stringResource(R.string.config_network_source_low_storage_desc)
}

@Composable
private fun couiAppNameSourceLabel(source: NetworkAppNameSource): String = when (source) {
    NetworkAppNameSource.ServerFilename -> stringResource(R.string.network_app_name_server)
    NetworkAppNameSource.ApkResources -> stringResource(R.string.network_app_name_resources)
}

@Composable
private fun couiAppNameSourceSummary(source: NetworkAppNameSource): String = when (source) {
    NetworkAppNameSource.ServerFilename -> stringResource(R.string.network_app_name_server_desc)
    NetworkAppNameSource.ApkResources -> stringResource(R.string.network_app_name_resources_desc)
}

@Composable
private fun couiHttpProfileLabel(profile: HttpProfile): String = when (profile) {
    HttpProfile.ALLOW_SECURE -> stringResource(R.string.lab_http_profile_secure)
    HttpProfile.ALLOW_LOCAL -> stringResource(R.string.lab_http_profile_local)
    HttpProfile.ALLOW_ALL -> stringResource(R.string.lab_http_profile_all)
}

@Composable
private fun couiGithubChannelLabel(channel: GithubUpdateChannel): String = when (channel) {
    GithubUpdateChannel.OFFICIAL -> stringResource(R.string.lab_update_github_proxy_official)
    GithubUpdateChannel.PROXY_7ED -> stringResource(R.string.lab_update_github_proxy_7ed)
    GithubUpdateChannel.CUSTOM -> stringResource(R.string.lab_update_github_proxy_custom)
}