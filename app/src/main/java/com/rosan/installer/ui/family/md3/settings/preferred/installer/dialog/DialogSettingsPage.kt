// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3Api::class)

package com.rosan.installer.ui.family.md3.settings.preferred.installer.dialog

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
import com.rosan.installer.ui.feature.settings.preferred.installer.dialog.DialogSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.installer.dialog.DialogSettingsViewModel
import com.rosan.installer.ui.md3.theme.getMaterial3AppBarColor
import com.rosan.installer.ui.md3.theme.installerMaterial3BlurEffect
import com.rosan.installer.ui.md3.theme.rememberMaterial3BlurBackdrop
import com.rosan.installer.ui.md3.widgets.setting.DropDownMenuWidget
import com.rosan.installer.ui.md3.widgets.setting.SegmentedColumn
import com.rosan.installer.ui.md3.widgets.setting.SwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DialogSettingsPage(useBlur: Boolean, viewModel: DialogSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)

    // Expand the top app bar by default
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
                    Text(stringResource(R.string.dialog_settings))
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
                    title = stringResource(R.string.installer_settings_dialog_mode_options),
                ) {
                    // 1. Comparison Display Behavior
                    item {
                        DropDownMenuWidget(
                            icon = AppIcons.SingleLineSettingIcon,
                            title = stringResource(id = R.string.install_comparison_display_behavior),
                            description = stringResource(
                                id = if (uiState.hideIdenticalComparisons) {
                                    R.string.install_comparison_show_differences_only_desc
                                } else {
                                    R.string.install_comparison_show_all_desc
                                },
                            ),
                            choice = if (uiState.hideIdenticalComparisons) 1 else 0,
                            data = listOf(
                                stringResource(R.string.install_comparison_show_all),
                                stringResource(R.string.install_comparison_show_differences_only),
                            ),
                            onChoiceChange = { choice ->
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeHideIdenticalComparisons(choice == 1),
                                )
                            },
                        )
                    }

                    // 2. Version Compare
                    item {
                        SwitchWidget(
                            icon = AppIcons.SingleLineSettingIcon,
                            title = stringResource(id = R.string.version_compare_in_single_line),
                            description = stringResource(id = R.string.version_compare_in_single_line_desc),
                            checked = uiState.versionCompareInSingleLine,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeVersionCompareInSingleLine(
                                        it,
                                    ),
                                )
                            },
                        )
                    }

                    // 2. SDK Compare
                    item {
                        SwitchWidget(
                            icon = AppIcons.MultiLineSettingIcon,
                            title = stringResource(id = R.string.sdk_compare_in_multi_line),
                            description = stringResource(id = R.string.sdk_compare_in_multi_line_desc),
                            checked = uiState.sdkCompareInMultiLine,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeSdkCompareInMultiLine(
                                        it,
                                    ),
                                )
                            },
                        )
                    }

                    // 3. Extended Menu
                    item {
                        SwitchWidget(
                            icon = AppIcons.MenuOpen,
                            title = stringResource(id = R.string.show_dialog_install_extended_menu),
                            description = stringResource(id = R.string.show_dialog_install_extended_menu_desc),
                            checked = uiState.showDialogInstallExtendedMenu,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeShowDialogInstallExtendedMenu(
                                        it,
                                    ),
                                )
                            },
                        )
                    }

                    // 4. Smart Suggestion
                    item {
                        SwitchWidget(
                            icon = AppIcons.Suggestion,
                            title = stringResource(id = R.string.show_intelligent_suggestion),
                            description = stringResource(id = R.string.show_intelligent_suggestion_desc),
                            checked = uiState.showSmartSuggestion,
                            onCheckedChange = {
                                viewModel.dispatch(DialogSettingsAction.ChangeShowSuggestion(it))
                            },
                        )
                    }

                    // 5. Expand Temporary Settings
                    item {
                        SwitchWidget(
                            icon = AppIcons.MultiLineSettingIcon,
                            title = stringResource(id = R.string.expand_temporary_settings_by_default),
                            description = stringResource(id = R.string.expand_temporary_settings_by_default_desc),
                            checked = uiState.expandTemporarySettingsByDefault,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeExpandTemporarySettingsByDefault(it),
                                )
                            },
                        )
                    }

                    // 6. Disable Notification
                    item {
                        SwitchWidget(
                            icon = AppIcons.NotificationDisabled,
                            title = stringResource(id = R.string.disable_notification_on_dismiss),
                            description = stringResource(id = R.string.close_notification_immediately_on_dialog_dismiss),
                            checked = uiState.disableNotificationForDialogInstall,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeShowDisableNotification(
                                        it,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item {
                SegmentedColumn(
                    title = stringResource(R.string.installer_settings_dialog_automation_options),
                ) {
                    // 1. Auto Silent Install
                    item {
                        SwitchWidget(
                            icon = AppIcons.PressInstallBackground,
                            title = stringResource(id = R.string.auto_background_install),
                            description = stringResource(id = R.string.auto_background_install_desc),
                            checked = uiState.autoSilentInstall,
                            onCheckedChange = {
                                viewModel.dispatch(DialogSettingsAction.ChangeAutoSilentInstall(it))
                            },
                        )
                    }

                    // 2. Long Click Background Install
                    item {
                        SwitchWidget(
                            icon = AppIcons.PressInstallBackground,
                            title = stringResource(id = R.string.long_click_background_install),
                            description = stringResource(id = R.string.long_click_background_install_desc),
                            checked = uiState.longClickBackgroundInstall,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    DialogSettingsAction.ChangeLongClickBackgroundInstall(
                                        it,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item {
                SegmentedColumn(
                    title = stringResource(R.string.extras),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Share,
                            title = stringResource(R.string.lab_tap_icon_to_share),
                            description = stringResource(R.string.lab_tap_icon_to_share_desc),
                            checked = uiState.tapIconToShare,
                            onCheckedChange = {
                                viewModel.dispatch(DialogSettingsAction.ChangeTapIconToShare(it))
                            },
                        )
                    }
                }
            }
        }
    }
}
