// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3Api::class)

package com.rosan.installer.ui.family.md3.settings.preferred.installer.authorizer

import android.os.Build
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.widget.setting.AppExpressiveBackButton
import com.rosan.installer.ui.feature.settings.preferred.installer.authorizer.AuthorizerCustAction
import com.rosan.installer.ui.feature.settings.preferred.installer.authorizer.AuthorizerCustViewModel
import com.rosan.installer.ui.md3.theme.getMaterial3AppBarColor
import com.rosan.installer.ui.md3.theme.installerMaterial3BlurEffect
import com.rosan.installer.ui.md3.theme.rememberMaterial3BlurBackdrop
import com.rosan.installer.ui.md3.widgets.setting.BaseItemContainer
import com.rosan.installer.ui.md3.widgets.setting.IntNumberPickerWidget
import com.rosan.installer.ui.md3.widgets.setting.SegmentedColumn
import com.rosan.installer.ui.md3.widgets.setting.SwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.blur.layerBackdrop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuthorizerCustPage(useBlur: Boolean, viewModel: AuthorizerCustViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val capabilityProvider = koinInject<DeviceCapabilityProvider>()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)

    val isSystemApp = capabilityProvider.isSystemApp

    LaunchedEffect(Unit) {
        topAppBarState.heightOffset = topAppBarState.heightOffsetLimit
    }

    val backdrop = rememberMaterial3BlurBackdrop(useBlur)

    Scaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeFlexibleTopAppBar(
                modifier = Modifier.installerMaterial3BlurEffect(backdrop),
                windowInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(left = 12.dp)),
                title = {
                    Text(stringResource(R.string.authorizer_customization))
                },
                navigationIcon = {
                    Row {
                        AppExpressiveBackButton { navigator.pop() }
                        Spacer(modifier = Modifier.size(16.dp))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = backdrop.getMaterial3AppBarColor(),
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    scrolledContainerColor = backdrop.getMaterial3AppBarColor(),
                ),
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
            contentPadding = paddingValues,
        ) {
            item {
                SegmentedColumn(
                    title = if (isSystemApp) {
                        stringResource(R.string.working_status_system_installer)
                    } else {
                        stringResource(R.string.config_authorizer_none)
                    },
                ) {
                    if (isSystemApp) {
                        item {
                            SwitchWidget(
                                icon = AppIcons.FlashPreferRoot,
                                title = stringResource(R.string.config_always_use_root_in_system),
                                description = stringResource(R.string.config_always_use_root_in_system_desc),
                                checked = uiState.alwaysUseRootInSystem,
                                onCheckedChange = {
                                    viewModel.dispatch(
                                        AuthorizerCustAction.ChangeAlwaysUseRootInSystem(
                                            it,
                                        ),
                                    )
                                },
                            )
                        }
                    }

                    if (!isSystemApp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        item {
                            SwitchWidget(
                                icon = AppIcons.InstallWithOutAction,
                                title = stringResource(R.string.lab_install_without_user_action),
                                description = stringResource(R.string.lab_install_without_user_action_desc),
                                checked = uiState.allowInstallWithoutUserAction,
                                onCheckedChange = {
                                    viewModel.dispatch(
                                        AuthorizerCustAction.ChangeAllowInstallWithoutUserAction(
                                            it,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item {
                SegmentedColumn(
                    title = stringResource(R.string.extras),
                ) {
                    if (!isSystemApp) {
                        item {
                            BaseItemContainer {
                                IntNumberPickerWidget(
                                    icon = AppIcons.Working,
                                    title = stringResource(R.string.close_session_countdown),
                                    description = stringResource(R.string.close_session_countdown_desc),
                                    value = uiState.closeSessionCountDown,
                                    startInt = 1,
                                    endInt = 10,
                                    stepSize = 1,
                                    onValueChange = {
                                        viewModel.dispatch(
                                            AuthorizerCustAction.ChangeCloseSessionCountDown(
                                                it,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
