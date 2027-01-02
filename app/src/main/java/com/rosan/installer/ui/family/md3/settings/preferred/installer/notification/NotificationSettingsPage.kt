// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3Api::class)

package com.rosan.installer.ui.family.md3.settings.preferred.installer.notification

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.widget.setting.AppExpressiveBackButton
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.NotificationSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.NotificationSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.labelRes
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.showVivoIslandBypass
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.vivoIslandBypassEnabled
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.vivoIslandBypassSummary
import com.rosan.installer.ui.md3.theme.getMaterial3AppBarColor
import com.rosan.installer.ui.md3.theme.installerMaterial3BlurEffect
import com.rosan.installer.ui.md3.theme.rememberMaterial3BlurBackdrop
import com.rosan.installer.ui.md3.widgets.setting.BaseItemContainer
import com.rosan.installer.ui.md3.widgets.setting.DropDownMenuWidget
import com.rosan.installer.ui.md3.widgets.setting.IntNumberPickerWidget
import com.rosan.installer.ui.md3.widgets.setting.SegmentedColumn
import com.rosan.installer.ui.md3.widgets.setting.SwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationSettingsPage(useBlur: Boolean, viewModel: NotificationSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()

    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)

    LaunchedEffect(Unit) {
        topAppBarState.heightOffset = topAppBarState.heightOffsetLimit
    }

    val styleOptions = uiState.styleOptions
    val styleNames = styleOptions.map { stringResource(it.labelRes) }

    val selectedIndex = uiState.selectedIndex
    val selectedStyle = uiState.selectedStyle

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
                    Text(stringResource(R.string.notification_settings))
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
                    title = stringResource(R.string.notification_style),
                ) {
                    item {
                        val isStyleSelectionEnabled = styleOptions.size > 1
                        DropDownMenuWidget(
                            icon = AppIcons.Palette,
                            title = stringResource(R.string.notification_style),
                            description = if (isStyleSelectionEnabled) {
                                styleNames[selectedIndex]
                            } else {
                                stringResource(
                                    R.string.notification_style_unsupported_desc,
                                )
                            },
                            enabled = isStyleSelectionEnabled,
                            choice = selectedIndex,
                            data = styleNames,
                            onChoiceChange = { index ->
                                viewModel.dispatch(NotificationSettingsAction.ChangeStyle(styleOptions[index]))
                            },
                        )
                    }
                    item(animatedVisibility = uiState.showVivoIslandBypass) {
                        SwitchWidget(
                            icon = AppIcons.Bypass,
                            title = stringResource(R.string.lab_vivo_island_bypass_restriction),
                            description = stringResource(uiState.vivoIslandBypassSummary),
                            checked = uiState.vivoIslandBypassRestriction,
                            enabled = uiState.vivoIslandBypassEnabled,
                            onCheckedChange = { viewModel.dispatch(NotificationSettingsAction.ChangeVivoIslandBypassRestriction(it)) },
                        )
                    }
                    item(animatedVisibility = selectedStyle == NotificationStyle.MI_ISLAND) {
                        SwitchWidget(
                            icon = AppIcons.Bypass,
                            title = stringResource(id = R.string.lab_mi_island_bypass_restriction),
                            description = stringResource(id = R.string.lab_mi_island_bypass_restriction_desc),
                            checked = uiState.miIslandBypassRestriction,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    NotificationSettingsAction.ChangeMiIslandBypassRestriction(
                                        it,
                                    ),
                                )
                            },
                        )
                    }
                    item(animatedVisibility = selectedStyle == NotificationStyle.MI_ISLAND && uiState.miIslandBypassRestriction) {
                        BaseItemContainer {
                            IntNumberPickerWidget(
                                icon = AppIcons.StopWatch,
                                title = stringResource(R.string.lab_mi_island_countdown),
                                description = stringResource(R.string.lab_mi_island_countdown_desc),
                                value = uiState.miIslandBlockingInterval,
                                startInt = 50,
                                endInt = 350,
                                onValueChange = {
                                    viewModel.dispatch(
                                        NotificationSettingsAction.ChangeMiIslandBlockingInterval(
                                            it,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                    item(animatedVisibility = selectedStyle == NotificationStyle.MI_ISLAND) {
                        SwitchWidget(
                            icon = AppIcons.Glow,
                            title = stringResource(id = R.string.lab_mi_island_outer_glow),
                            description = stringResource(id = R.string.lab_mi_island_outer_glow_desc),
                            checked = uiState.miIslandOuterGlow,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    NotificationSettingsAction.ChangeMiIslandOuterGlow(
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
                    title = stringResource(R.string.config_label_preferences),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Dialog,
                            title = stringResource(id = R.string.show_dialog_when_pressing_notification),
                            description = stringResource(id = R.string.change_notification_touch_behavior),
                            checked = uiState.showDialogOnPress,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    NotificationSettingsAction.ChangeShowDialogOnPress(
                                        it,
                                    ),
                                )
                            },
                        )
                    }

                    item {
                        AutoClearNotificationTimeWidget(
                            currentValue = uiState.successAutoClearSeconds,
                            onValueChange = { seconds ->
                                viewModel.dispatch(
                                    NotificationSettingsAction.ChangeAutoClearSeconds(
                                        seconds,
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

/**
 * A DropDownMenuWidget for selecting the auto-clear time for success notifications.
 */
@Composable
private fun AutoClearNotificationTimeWidget(currentValue: Int, onValueChange: (Int) -> Unit) {
    val options = remember { listOf(0, 3, 5, 10, 15, 20, 30) }

    val selectedIndex = remember(currentValue, options) {
        options.indexOf(currentValue).coerceAtLeast(0)
    }
    val currentOption = options.getOrElse(selectedIndex) { 0 }

    val descriptionText = if (currentOption == 0) {
        stringResource(R.string.installer_settings_auto_clear_time_never_desc)
    } else {
        stringResource(
            R.string.installer_settings_auto_clear_time_seconds_format_desc,
            currentOption,
        )
    }

    val dropdownItems = options.map { time ->
        if (time == 0) {
            stringResource(R.string.installer_settings_auto_clear_time_never)
        } else {
            stringResource(R.string.installer_settings_auto_clear_time_seconds_format, time)
        }
    }

    DropDownMenuWidget(
        icon = AppIcons.Timer,
        title = stringResource(id = R.string.installer_settings_auto_clear_success_notification),
        description = descriptionText,
        choice = selectedIndex,
        data = dropdownItems,
        onChoiceChange = { newIndex ->
            val newValue = options.getOrElse(newIndex) { 0 }
            if (currentValue != newValue) {
                onValueChange(newValue)
            }
        },
    )
}
