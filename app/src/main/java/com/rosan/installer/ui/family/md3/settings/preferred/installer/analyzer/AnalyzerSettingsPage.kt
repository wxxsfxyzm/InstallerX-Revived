// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3Api::class)

package com.rosan.installer.ui.family.md3.settings.preferred.installer.analyzer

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
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.widget.setting.AppExpressiveBackButton
import com.rosan.installer.ui.feature.settings.preferred.installer.analyzer.AnalyzerSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.installer.analyzer.AnalyzerSettingsViewModel
import com.rosan.installer.ui.md3.theme.getMaterial3AppBarColor
import com.rosan.installer.ui.md3.theme.installerMaterial3BlurEffect
import com.rosan.installer.ui.md3.theme.rememberMaterial3BlurBackdrop
import com.rosan.installer.ui.md3.widgets.setting.SegmentedColumn
import com.rosan.installer.ui.md3.widgets.setting.SwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnalyzerSettingsPage(useBlur: Boolean, viewModel: AnalyzerSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)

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
                    Text(stringResource(R.string.analyzer_settings))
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
            // --- Signature Check ---
            item {
                SegmentedColumn(
                    title = stringResource(R.string.installer_settings_signature_check),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.InstallRequestUpdateOwnership,
                            title = stringResource(R.string.config_check_app_signature),
                            description = stringResource(R.string.config_check_app_signature_desc),
                            checked = uiState.checkAppSignature,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeCheckAppSignature(it))
                            },
                        )
                    }

                    item(animatedVisibility = uiState.checkAppSignature) {
                        SwitchWidget(
                            icon = AppIcons.Info,
                            title = stringResource(R.string.config_check_source_stamp),
                            description = stringResource(R.string.config_check_source_stamp_desc),
                            checked = uiState.checkSourceStamp,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeCheckSourceStamp(it))
                            },
                        )
                    }

                    item(animatedVisibility = uiState.checkAppSignature) {
                        SwitchWidget(
                            icon = AppIcons.Info,
                            title = stringResource(R.string.config_show_signature_info_on_match),
                            description = stringResource(R.string.config_show_signature_info_on_match_desc),
                            checked = uiState.showSignatureInfoOnMatch,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeShowSignatureInfoOnMatch(it))
                            },
                        )
                    }

                    item(animatedVisibility = uiState.checkAppSignature) {
                        SwitchWidget(
                            icon = AppIcons.InstallAllowSigUnknown,
                            title = stringResource(R.string.config_show_signature_details),
                            description = stringResource(R.string.config_show_signature_details_desc),
                            checked = uiState.showSignatureDetails,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeShowSignatureDetails(it))
                            },
                        )
                    }
                }
            }

            // --- Architecture Detection ---
            item {
                SegmentedColumn(
                    title = stringResource(R.string.installer_settings_architecture_detection),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Info,
                            title = stringResource(R.string.config_show_architecture_info),
                            description = stringResource(R.string.config_show_architecture_info_desc),
                            checked = uiState.showArchitectureInfo,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeShowArchitectureInfo(it))
                            },
                        )
                    }

                    item(animatedVisibility = uiState.showArchitectureInfo) {
                        SwitchWidget(
                            icon = AppIcons.Info,
                            title = stringResource(R.string.config_scan_bundle_architectures),
                            description = stringResource(R.string.config_scan_bundle_architectures_desc),
                            checked = uiState.scanBundleArchitectures,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeScanBundleArchitectures(it))
                            },
                        )
                    }
                }
            }

            // --- Xposed Detection ---
            item {
                SegmentedColumn(
                    title = stringResource(R.string.installer_settings_xposed_detection),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Xposed,
                            title = stringResource(R.string.config_detect_xposed_module),
                            description = stringResource(R.string.config_detect_xposed_module_desc),
                            checked = uiState.detectXposedModule,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeDetectXposedModule(it))
                            },
                        )
                    }

                    item(animatedVisibility = uiState.detectXposedModule) {
                        SwitchWidget(
                            icon = AppIcons.LSPosed,
                            title = stringResource(R.string.config_quick_open_lsposed),
                            description = stringResource(R.string.config_quick_open_lsposed_desc),
                            checked = uiState.quickOpenLSPosed,
                            onCheckedChange = {
                                viewModel.dispatch(AnalyzerSettingsAction.ChangeQuickOpenLSPosed(it))
                            },
                        )
                    }
                }
            }
        }
    }
}
