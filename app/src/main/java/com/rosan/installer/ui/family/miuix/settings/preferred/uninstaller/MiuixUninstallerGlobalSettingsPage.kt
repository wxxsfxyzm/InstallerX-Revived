// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.preferred.uninstaller

import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.core.bitmask.hasFlag
import com.rosan.installer.domain.engine.model.install.UninstallFlags
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.ui.activity.UninstallerActivity
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixBackButton
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixSpinnerPreference
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopAppBar
import com.rosan.installer.ui.family.miuix.widgets.MiuixCustomAuthorizerDialog
import com.rosan.installer.ui.family.miuix.widgets.MiuixUninstallPackageDialog
import com.rosan.installer.ui.family.miuix.widgets.installerMiuixTopBarScroll
import com.rosan.installer.ui.feature.settings.preferred.uninstaller.UninstallerSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.uninstaller.UninstallerSettingsEvent
import com.rosan.installer.ui.feature.settings.preferred.uninstaller.UninstallerSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.uninstaller.uninstallAuthorizerLabels
import com.rosan.installer.ui.miuix.theme.rememberMiuixBlurBackdrop
import com.rosan.installer.ui.miuix.widgets.InstallerMiuixBackdropSurface
import com.rosan.installer.ui.miuix.widgets.MiuixNavigationItemWidget
import com.rosan.installer.ui.miuix.widgets.MiuixSwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun MiuixUninstallerGlobalSettingsPage(useBlur: Boolean, viewModel: UninstallerSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val labels = uninstallAuthorizerLabels()
    val showCommandDialog = remember { mutableStateOf(false) }
    val selectAuthorizer: (Int) -> Unit = { index ->
        val authorizer = Authorizer.entries[index]
        if (authorizer == Authorizer.Customize) {
            showCommandDialog.value = true
        } else {
            viewModel.dispatch(UninstallerSettingsAction.ChangeAuthorizer(authorizer))
        }
    }
    if (showCommandDialog.value) {
        MiuixCustomAuthorizerDialog(
            showState = showCommandDialog,
            initialAuthorizer = uiState.customCommand,
            onDismiss = { showCommandDialog.value = false },
            onConfirm = { command ->
                viewModel.dispatch(UninstallerSettingsAction.ChangeAuthorizer(Authorizer.Customize, command))
                showCommandDialog.value = false
            },
        )
    }

    val scrollBehavior = MiuixScrollBehavior()
    var showUninstallInputDialog = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UninstallerSettingsEvent.ShowMessage -> context.toast(event.resId)
            }
        }
    }

    MiuixUninstallPackageDialog(
        showState = showUninstallInputDialog,
        onDismiss = { showUninstallInputDialog.value = false },
        onConfirm = { packageName ->
            showUninstallInputDialog.value = false
            val intent = Intent(context, UninstallerActivity::class.java).apply {
                putExtra("package_name", packageName)
            }
            context.startActivity(intent)
        },
    )

    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()

    val topBarBackdrop = rememberMiuixBlurBackdrop(useBlur)

    Scaffold(
        topBar = {
            InstallerMiuixTopAppBar(
                backdrop = topBarBackdrop,
                title = stringResource(R.string.uninstaller_settings),
                navigationIcon = {
                    InstallerMiuixBackButton(onClick = { navigator.pop() })
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        InstallerMiuixBackdropSurface(
            backdrop = topBarBackdrop,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .installerMiuixTopBarScroll(scrollBehavior),
                contentPadding = PaddingValues(
                    start = horizontalSafeInsets.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = horizontalSafeInsets.calculateEndPadding(layoutDirection),
                ),
                overscrollEffect = null,
            ) {
                item { Spacer(modifier = Modifier.size(12.dp)) }
                item { SmallTitle(stringResource(R.string.global)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        InstallerMiuixSpinnerPreference(
                            title = stringResource(R.string.uninstall_authorizer),
                            items = labels.map { DropdownItem(title = it) },
                            selectedIndex = uiState.authorizer.ordinal,
                            onSelectedIndexChange = selectAuthorizer,
                        )
                        if (uiState.authorizer == Authorizer.Customize) {
                            MiuixNavigationItemWidget(
                                title = stringResource(R.string.config_authorizer_customize),
                                description = uiState.customCommand,
                            ) { showCommandDialog.value = true }
                        }
                        MiuixSwitchWidget(
                            title = stringResource(id = R.string.uninstall_keep_data),
                            description = stringResource(id = R.string.uninstall_keep_data_desc),
                            checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_KEEP_DATA),
                            onCheckedChange = {
                                viewModel.dispatch(
                                    UninstallerSettingsAction.ToggleGlobalUninstallFlag(UninstallFlags.DELETE_KEEP_DATA, it),
                                )
                            },
                        )
                        MiuixSwitchWidget(
                            title = stringResource(id = R.string.uninstall_all_users),
                            description = stringResource(id = R.string.uninstall_all_users_desc),
                            checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_ALL_USERS),
                            onCheckedChange = {
                                viewModel.dispatch(
                                    UninstallerSettingsAction.ToggleGlobalUninstallFlag(UninstallFlags.DELETE_ALL_USERS, it),
                                )
                            },
                        )
                        MiuixSwitchWidget(
                            title = stringResource(id = R.string.uninstall_delete_system_app),
                            description = stringResource(id = R.string.uninstall_delete_system_app_desc),
                            checked = uiState.uninstallFlags.hasFlag(UninstallFlags.DELETE_SYSTEM_APP),
                            onCheckedChange = {
                                viewModel.dispatch(
                                    UninstallerSettingsAction.ToggleGlobalUninstallFlag(UninstallFlags.DELETE_SYSTEM_APP, it),
                                )
                            },
                        )
                        if (BiometricManager
                                .from(LocalContext.current)
                                .canAuthenticate(BIOMETRIC_WEAK or BIOMETRIC_STRONG or DEVICE_CREDENTIAL) ==
                            BiometricManager.BIOMETRIC_SUCCESS
                        ) {
                            MiuixSwitchWidget(
                                icon = AppIcons.BiometricAuth,
                                title = stringResource(R.string.uninstaller_settings_require_biometric_auth),
                                description = stringResource(R.string.uninstaller_settings_require_biometric_auth_desc),
                                checked = uiState.uninstallerRequireBiometricAuth,
                                onCheckedChange = {
                                    viewModel.dispatch(UninstallerSettingsAction.ChangeBiometricAuth(it))
                                },
                            )
                        }
                    }
                }
                item { SmallTitle(stringResource(R.string.uninstall_call_uninstaller)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 16.dp),
                    ) {
                        MiuixNavigationItemWidget(
                            title = stringResource(R.string.uninstall_call_uninstaller_manually),
                            description = stringResource(R.string.uninstall_call_uninstaller_manually_desc),
                        ) {
                            showUninstallInputDialog.value = true
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}
