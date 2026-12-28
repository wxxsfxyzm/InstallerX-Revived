// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.preferred.installer.analyzer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixBackButton
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopAppBar
import com.rosan.installer.ui.family.miuix.widgets.installerMiuixTopBarScroll
import com.rosan.installer.ui.feature.settings.preferred.installer.analyzer.AnalyzerSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.installer.analyzer.AnalyzerSettingsViewModel
import com.rosan.installer.ui.miuix.theme.rememberMiuixBlurBackdrop
import com.rosan.installer.ui.miuix.widgets.InstallerMiuixBackdropSurface
import com.rosan.installer.ui.miuix.widgets.MiuixSwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun MiuixAnalyzerSettingsPage(useBlur: Boolean, viewModel: AnalyzerSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()

    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()

    val topBarBackdrop = rememberMiuixBlurBackdrop(useBlur)

    Scaffold(
        topBar = {
            InstallerMiuixTopAppBar(
                backdrop = topBarBackdrop,
                title = stringResource(R.string.analyzer_settings),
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
                item { SmallTitle(stringResource(R.string.installer_settings_signature_check)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        MiuixSwitchWidget(
                            title = stringResource(R.string.config_check_app_signature),
                            description = stringResource(R.string.config_check_app_signature_desc),
                            checked = uiState.checkAppSignature,
                            onCheckedChange = { viewModel.dispatch(AnalyzerSettingsAction.ChangeCheckAppSignature(it)) },
                        )

                        AnimatedVisibility(
                            visible = uiState.checkAppSignature,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(R.string.config_check_source_stamp),
                                description = stringResource(R.string.config_check_source_stamp_desc),
                                checked = uiState.checkSourceStamp,
                                onCheckedChange = {
                                    viewModel.dispatch(AnalyzerSettingsAction.ChangeCheckSourceStamp(it))
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = uiState.checkAppSignature,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(R.string.config_show_signature_info_on_match),
                                description = stringResource(R.string.config_show_signature_info_on_match_desc),
                                checked = uiState.showSignatureInfoOnMatch,
                                onCheckedChange = {
                                    viewModel.dispatch(AnalyzerSettingsAction.ChangeShowSignatureInfoOnMatch(it))
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = uiState.checkAppSignature,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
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

                item { SmallTitle(stringResource(R.string.installer_settings_architecture_detection)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        MiuixSwitchWidget(
                            title = stringResource(R.string.config_show_architecture_info),
                            description = stringResource(R.string.config_show_architecture_info_desc),
                            checked = uiState.showArchitectureInfo,
                            onCheckedChange = { viewModel.dispatch(AnalyzerSettingsAction.ChangeShowArchitectureInfo(it)) },
                        )

                        AnimatedVisibility(
                            visible = uiState.showArchitectureInfo,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(R.string.config_scan_bundle_architectures),
                                description = stringResource(R.string.config_scan_bundle_architectures_desc),
                                checked = uiState.scanBundleArchitectures,
                                onCheckedChange = { viewModel.dispatch(AnalyzerSettingsAction.ChangeScanBundleArchitectures(it)) },
                            )
                        }
                    }
                }

                item { SmallTitle(stringResource(R.string.installer_settings_xposed_detection)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        MiuixSwitchWidget(
                            title = stringResource(R.string.config_detect_xposed_module),
                            description = stringResource(R.string.config_detect_xposed_module_desc),
                            checked = uiState.detectXposedModule,
                            onCheckedChange = { viewModel.dispatch(AnalyzerSettingsAction.ChangeDetectXposedModule(it)) },
                        )

                        AnimatedVisibility(
                            visible = uiState.detectXposedModule,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(R.string.config_quick_open_lsposed),
                                description = stringResource(R.string.config_quick_open_lsposed_desc),
                                checked = uiState.quickOpenLSPosed,
                                onCheckedChange = { viewModel.dispatch(AnalyzerSettingsAction.ChangeQuickOpenLSPosed(it)) },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}
