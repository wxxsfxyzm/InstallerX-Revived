// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.home

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.core.env.DeviceConfig
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixTopAppBar
import com.rosan.installer.ui.family.miuix.widgets.installerMiuixTopBarScroll
import com.rosan.installer.ui.feature.settings.home.HomePageViewAction
import com.rosan.installer.ui.feature.settings.home.HomePageViewEvent
import com.rosan.installer.ui.feature.settings.home.HomePageViewModel
import com.rosan.installer.ui.feature.settings.home.HomePageViewState
import com.rosan.installer.ui.miuix.theme.rememberMiuixBlurBackdrop
import com.rosan.installer.ui.miuix.widgets.InstallerMiuixBackdropSurface
import com.rosan.installer.ui.miuix.widgets.rememberMiuixPageContentInsets
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.ui.navigation.Route
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.miuixHomeStatusCardColorActivated
import com.rosan.installer.ui.theme.miuixHomeStatusCardColorDeactivated
import com.rosan.installer.ui.util.OnLifecycleEvent
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun MiuixHomePage(
    enableBlur: Boolean,
    useOs4: Boolean = false,
    viewModel: HomePageViewModel = koinViewModel(),
    title: String,
    configCount: Int = 0,
    outerPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    onNavigateToProfiles: () -> Unit = {},
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val isContentScrolled by remember { computedStateOf { listState.canScrollBackward } }
    val scrollBehavior = MiuixScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    OnLifecycleEvent(event = Lifecycle.Event.ON_RESUME) {
        viewModel.dispatch(HomePageViewAction.RefreshActivateStatus)
    }

    @SuppressLint("LocalContextGetResourceValueCall")
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is HomePageViewEvent.ShowDefaultInstallerResult -> {
                    snackbarHostState.showSnackbar(context.getString(event.messageResId))
                }

                is HomePageViewEvent.ShowDefaultInstallerErrorDetail -> {
                    snackbarHostState.showSnackbar(context.getString(event.titleResId))
                }
            }
        }
    }

    val backdrop = rememberMiuixBlurBackdrop(enableBlur)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = rememberMiuixPageContentInsets(),
        topBar = {
            InstallerMiuixTopAppBar(
                useOs4 = useOs4,
                backdrop = backdrop,
                isContentScrolled = isContentScrolled,
                title = title,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        InstallerMiuixBackdropSurface(
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .installerMiuixTopBarScroll(scrollBehavior),
                contentPadding = PaddingValues(
                    start = innerPadding.calculateStartPadding(layoutDirection) + 12.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 12.dp,
                    bottom = outerPadding.calculateBottomPadding(),
                ),
                overscrollEffect = null,
            ) {
                item {
                    MiuixStatusGrid(
                        uiState = uiState,
                        configCount = configCount,
                        onInstallerClick = { navigator.push(Route.DefaultInstaller) },
                        onAuthorizersClick = { navigator.push(Route.Priv) },
                        onProfilesClick = onNavigateToProfiles,
                    )
                }

                item {
                    Card(modifier = Modifier.padding(vertical = 12.dp)) {
                        BasicComponent(
                            title = stringResource(R.string.home_device_info_model),
                            summary = uiState.deviceName,
                        )
                        BasicComponent(
                            title = stringResource(R.string.home_device_info_system),
                            summary = DeviceConfig.systemVersion,
                        )
                        val isCustomizeAuthorizer = uiState.globalAuthorizer == Authorizer.Customize
                        val authorizerText = when {
                            isCustomizeAuthorizer ->
                                uiState.customizeAuthorizer
                                    .takeIf { it.isNotBlank() }
                                    ?.let { stringResource(R.string.config_authorizer_command_desc, it) }
                                    ?: stringResource(R.string.config_authorizer_customize)

                            uiState.isSystemApp -> stringResource(R.string.working_status_system_installer)

                            uiState.globalAuthorizer == Authorizer.Shizuku -> {
                                stringResource(R.string.config_authorizer_shizuku) + " " + when {
                                    uiState.shizukuAuthorized -> "(${uiState.shizukuMode.desc})"
                                    uiState.shizukuAvailable -> "(${stringResource(R.string.shizuku_not_authorized)})"
                                    else -> "(${stringResource(R.string.shizuku_not_available)})"
                                }
                            }

                            uiState.globalAuthorizer == Authorizer.Root -> {
                                stringResource(R.string.config_authorizer_root) + " " + if (uiState.rootMode != RootMode.None) {
                                    "(${uiState.rootMode.name})"
                                } else {
                                    "(${stringResource(R.string.unavailable)})"
                                }
                            }

                            uiState.globalAuthorizer == Authorizer.Dhizuku -> {
                                stringResource(R.string.config_authorizer_dhizuku) + " " + when {
                                    uiState.dhizukuAuthorized -> "(${stringResource(R.string.activate)})"
                                    uiState.dhizukuAvailable -> "(${stringResource(R.string.dhizuku_not_authorized)})"
                                    else -> "(${stringResource(R.string.dhizuku_not_available)})"
                                }
                            }

                            else -> stringResource(uiState.globalAuthorizer.displayNameRes)
                        }
                        BasicComponent(
                            title = stringResource(R.string.home_device_info_active_authorizer),
                            summary = authorizerText,
                        )
                        BasicComponent(
                            title = stringResource(R.string.home_device_info_default_installer),
                            summary = uiState.defaultInstaller,
                        )
                    }
                }

                item {
                    Card(modifier = Modifier.padding(bottom = 12.dp)) {
                        BasicComponent(
                            title = stringResource(R.string.home_learn_more_installerx_title),
                            summary = stringResource(R.string.home_learn_more_installerx_desc),
                            endActions = {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_link_icon),
                                    contentDescription = null,
                                )
                            },
                            onClick = { uriHandler.openUri("https://wxxsfxyzm.github.io/InstallerX-Revived-Website/") },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.navigationBarsPadding()) }
            }
        }
    }
}

@Composable
private fun MiuixStatusGrid(
    uiState: HomePageViewState,
    configCount: Int,
    onInstallerClick: () -> Unit,
    onAuthorizersClick: () -> Unit,
    onProfilesClick: () -> Unit,
) {
    val isActive = uiState.isDefaultInstaller || uiState.isSystemApp
    val isSystemInstallerActive = uiState.isSystemApp && uiState.globalAuthorizer == Authorizer.None

    // 1. Calculate container background color based on state and theme
    val containerColor = if (isActive) {
        when {
            isDynamicColor -> MiuixTheme.colorScheme.secondaryContainerVariant
            InstallerTheme.isDark -> Color(0xFF1A3825)
            else -> Color(0xFFDFFAE4)
        }
    } else {
        when {
            isDynamicColor -> MiuixTheme.colorScheme.errorContainer
            InstallerTheme.isDark -> Color(0xFF381A1A)
            else -> Color(0xFFFAEEEE)
        }
    }

    // 2. Calculate text content color
    // Use proper Material 3 on-container colors for dynamic, and fallback to onSurface (black/white) for hardcoded
    val textContentColor = if (isActive) {
        if (isDynamicColor) MiuixTheme.colorScheme.onSecondaryContainerVariant else MiuixTheme.colorScheme.onSurface
    } else {
        if (isDynamicColor) MiuixTheme.colorScheme.onErrorContainer else MiuixTheme.colorScheme.onSurface
    }

    // 3. Derive description text color with slight transparency for hierarchy
    val descTextColor = textContentColor.copy(alpha = 0.8f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Large Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.defaultColors(color = containerColor),
            onClick = onInstallerClick,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Tilt,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Background Icon
                // Keep the icon colorful to maintain visual appeal, independent of text color
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .offset(50.dp, 38.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Icon(
                        modifier = Modifier.size(170.dp),
                        imageVector = if (isActive) AppIcons.Active else Icons.Rounded.ErrorOutline,
                        tint = if (isActive) {
                            if (isDynamicColor) {
                                MiuixTheme.colorScheme.primary.copy(
                                    alpha = 0.8f,
                                )
                            } else {
                                miuixHomeStatusCardColorActivated
                            }
                        } else {
                            if (isDynamicColor) {
                                MiuixTheme.colorScheme.error.copy(
                                    alpha = 0.8f,
                                )
                            } else {
                                miuixHomeStatusCardColorDeactivated
                            }
                        },
                        contentDescription = null,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(all = 16.dp),
                ) {
                    // Slot 1: Main Status Title
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(
                            when {
                                uiState.isSystemApp -> R.string.working_status_system_installer
                                uiState.isDefaultInstaller -> R.string.working_status_default_installer
                                else -> R.string.working_status_not_default_installer
                            },
                        ),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textContentColor,
                    )
                    Spacer(Modifier.height(2.dp))

                    // Slot 2: Status Description
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(
                            if (uiState.isSystemApp) {
                                R.string.working_status_system_installer_desc
                            } else if (uiState.isDefaultInstaller) {
                                R.string.working_status_default_installer_desc
                            } else {
                                R.string.working_status_not_default_installer_click_details
                            },
                        ),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = descTextColor,
                    )

                    Spacer(Modifier.height(36.dp))

                    // Slot 3: Current Authorizer Type
                    if (!isSystemInstallerActive) {
                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = stringResource(uiState.globalAuthorizer.displayNameRes),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = descTextColor,
                        )
                    } else {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }

        // Two smaller cards placed flat on the second row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiuixStatCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                title = stringResource(R.string.home_stat_authorizers),
                value = uiState.availableAuthorizerCount.toString(),
                onClick = onAuthorizersClick,
            )
            MiuixStatCard(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                title = stringResource(R.string.home_stat_profiles),
                value = configCount.toString(),
                onClick = onProfilesClick,
            )
        }
    }
}

@Composable
private fun MiuixStatCard(modifier: Modifier = Modifier, title: String, value: String, onClick: () -> Unit) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(16.dp),
        onClick = onClick,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                modifier = Modifier.fillMaxWidth(),
                text = title,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                modifier = Modifier.fillMaxWidth(),
                text = value,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MiuixStatusGridPreview() {
    val uiState = HomePageViewState(
        isDefaultInstaller = true,
        availableAuthorizerCount = 3,
        isSystemApp = false,
    )
    MiuixStatusGrid(
        uiState = uiState,
        configCount = 5,
        onInstallerClick = {},
        onAuthorizersClick = {},
        onProfilesClick = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun MiuixStatusGridInactivePreview() {
    val uiState = HomePageViewState(
        isDefaultInstaller = false,
        availableAuthorizerCount = 1,
        isSystemApp = false,
    )
    MiuixStatusGrid(
        uiState = uiState,
        configCount = 2,
        onInstallerClick = {},
        onAuthorizersClick = {},
        onProfilesClick = {},
    )
}
