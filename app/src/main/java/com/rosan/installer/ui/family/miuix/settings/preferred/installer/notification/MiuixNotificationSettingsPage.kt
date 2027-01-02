// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.preferred.installer.notification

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.preferences.NotificationStyle
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixBackButton
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixSpinnerPreference
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopAppBar
import com.rosan.installer.ui.family.miuix.widgets.installerMiuixTopBarScroll
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.NotificationSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.NotificationSettingsViewModel
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.labelRes
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.showVivoIslandBypass
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.vivoIslandBypassEnabled
import com.rosan.installer.ui.feature.settings.preferred.installer.notification.vivoIslandBypassSummary
import com.rosan.installer.ui.miuix.theme.rememberMiuixBlurBackdrop
import com.rosan.installer.ui.miuix.widgets.InstallerMiuixBackdropSurface
import com.rosan.installer.ui.miuix.widgets.MiuixIntNumberPickerWidget
import com.rosan.installer.ui.miuix.widgets.MiuixSwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun MiuixNotificationSettingsPage(useBlur: Boolean, viewModel: NotificationSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()

    val scrollBehavior = MiuixScrollBehavior()

    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()

    val styleOptions = uiState.styleOptions
    val styleNames = styleOptions.map { stringResource(it.labelRes) }

    // Convert the string list to DropdownItem list for InstallerMiuixSpinnerPreference
    val spinnerEntries = remember(styleNames) {
        styleNames.map { DropdownItem(title = it) }
    }

    val selectedIndex = uiState.selectedIndex
    val selectedStyle = uiState.selectedStyle

    val topBarBackdrop = rememberMiuixBlurBackdrop(useBlur)

    Scaffold(
        topBar = {
            InstallerMiuixTopAppBar(
                backdrop = topBarBackdrop,
                title = stringResource(R.string.notification_settings),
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
                item { SmallTitle(stringResource(R.string.notification_style)) }

                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        // 1. Notification style dropdown
                        val isStyleSelectionEnabled = styleOptions.size > 1

                        InstallerMiuixSpinnerPreference(
                            title = stringResource(R.string.notification_style),
                            // Show "unsupported" only if no advanced styles are available
                            summary = if (isStyleSelectionEnabled) {
                                styleNames[selectedIndex]
                            } else {
                                stringResource(R.string.notification_style_unsupported_desc)
                            },
                            enabled = isStyleSelectionEnabled,
                            items = spinnerEntries,
                            selectedIndex = selectedIndex,
                            onSelectedIndexChange = { index ->
                                viewModel.dispatch(NotificationSettingsAction.ChangeStyle(styleOptions[index]))
                            },
                        )

                        // 2. vivo Atomic Island bypass restriction (animated visibility)
                        AnimatedVisibility(
                            visible = uiState.showVivoIslandBypass,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(R.string.lab_vivo_island_bypass_restriction),
                                description = stringResource(uiState.vivoIslandBypassSummary),
                                checked = uiState.vivoIslandBypassRestriction,
                                enabled = uiState.vivoIslandBypassEnabled,
                                onCheckedChange = { viewModel.dispatch(NotificationSettingsAction.ChangeVivoIslandBypassRestriction(it)) },
                            )
                        }

                        // 3. Mi Island bypass restriction (animated visibility)
                        AnimatedVisibility(
                            visible = selectedStyle == NotificationStyle.MI_ISLAND,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(id = R.string.lab_mi_island_bypass_restriction),
                                description = stringResource(id = R.string.lab_mi_island_bypass_restriction_desc),
                                checked = uiState.miIslandBypassRestriction,
                                onCheckedChange = {
                                    viewModel.dispatch(NotificationSettingsAction.ChangeMiIslandBypassRestriction(it))
                                },
                            )
                        }
                        // 4. Mi Island network blocking duration (animated visibility)
                        AnimatedVisibility(
                            visible = selectedStyle == NotificationStyle.MI_ISLAND && uiState.miIslandBypassRestriction,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixIntNumberPickerWidget(
                                title = stringResource(R.string.lab_mi_island_countdown),
                                description = stringResource(R.string.lab_mi_island_countdown_desc),
                                value = uiState.miIslandBlockingInterval,
                                startInt = 50,
                                endInt = 350,
                            ) {
                                viewModel.dispatch(NotificationSettingsAction.ChangeMiIslandBlockingInterval(it))
                            }
                        }
                        // 5. Mi Island outer glow (animated visibility)
                        AnimatedVisibility(
                            visible = selectedStyle == NotificationStyle.MI_ISLAND,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MiuixSwitchWidget(
                                title = stringResource(id = R.string.lab_mi_island_outer_glow),
                                description = stringResource(id = R.string.lab_mi_island_outer_glow_desc),
                                checked = uiState.miIslandOuterGlow,
                                onCheckedChange = {
                                    viewModel.dispatch(NotificationSettingsAction.ChangeMiIslandOuterGlow(it))
                                },
                            )
                        }
                    }
                }
                item { SmallTitle(stringResource(R.string.config_label_preferences)) }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        // 6. Show dialog when pressing notification
                        MiuixSwitchWidget(
                            title = stringResource(id = R.string.show_dialog_when_pressing_notification),
                            description = stringResource(id = R.string.change_notification_touch_behavior),
                            checked = uiState.showDialogOnPress,
                            onCheckedChange = {
                                viewModel.dispatch(NotificationSettingsAction.ChangeShowDialogOnPress(it))
                            },
                        )

                        // 7. Auto-clear success notification time
                        MiuixAutoClearNotificationTimeWidget(
                            currentValue = uiState.successAutoClearSeconds,
                            onValueChange = { seconds ->
                                viewModel.dispatch(NotificationSettingsAction.ChangeAutoClearSeconds(seconds))
                            },
                        )
                    }
                }

                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

/**
 * Widget for selecting notification auto-clear time.
 */
@Composable
private fun MiuixAutoClearNotificationTimeWidget(modifier: Modifier = Modifier, currentValue: Int, onValueChange: (Int) -> Unit) {
    val context = LocalContext.current
    val options = remember { listOf(0, 3, 5, 10, 15, 20, 30) } // 0 means "Never"

    val entries = remember(options) {
        options.map { time ->
            val text = if (time == 0) {
                context.getString(R.string.installer_settings_auto_clear_time_never)
            } else {
                context.getString(R.string.installer_settings_auto_clear_time_seconds_format, time)
            }
            DropdownItem(title = text)
        }
    }

    val selectedIndex = remember(currentValue, options) {
        options.indexOf(currentValue).coerceAtLeast(0)
    }

    InstallerMiuixSpinnerPreference(
        modifier = modifier,
        title = stringResource(id = R.string.installer_settings_auto_clear_success_notification),
        summary = stringResource(id = R.string.installer_settings_auto_clear_success_notification_desc),
        items = entries,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { newIndex ->
            val newValue = options[newIndex]
            if (currentValue != newValue) {
                onValueChange(newValue)
            }
        },
    )
}
