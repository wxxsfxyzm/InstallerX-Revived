// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3Api::class)

package com.rosan.installer.ui.family.md3.settings.preferred.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.core.env.AppConfig
import com.rosan.installer.domain.device.model.ShizukuMode
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.domain.settings.model.preferences.SmartAuthorizerCandidate
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.widget.card.AppInfoTipCard
import com.rosan.installer.ui.family.md3.widget.dialog.RootImplementationSelectionDialog
import com.rosan.installer.ui.family.md3.widget.setting.AppExpressiveBackButton
import com.rosan.installer.ui.feature.settings.preferred.lab.LabSettingsAction
import com.rosan.installer.ui.feature.settings.preferred.lab.LabSettingsViewModel
import com.rosan.installer.ui.md3.theme.getMaterial3AppBarColor
import com.rosan.installer.ui.md3.theme.installerMaterial3BlurEffect
import com.rosan.installer.ui.md3.theme.rememberMaterial3BlurBackdrop
import com.rosan.installer.ui.md3.widgets.setting.BaseWidget
import com.rosan.installer.ui.md3.widgets.setting.DraggableList
import com.rosan.installer.ui.md3.widgets.setting.DropDownMenuWidget
import com.rosan.installer.ui.md3.widgets.setting.SegmentedColumn
import com.rosan.installer.ui.md3.widgets.setting.SwitchWidget
import com.rosan.installer.ui.navigation.LocalNavigator
import com.rosan.installer.util.toast
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.nav.gesture.WindowNavigationEventBridge

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LabPage(useBlur: Boolean, viewModel: LabSettingsViewModel = koinViewModel()) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val capabilityProvider = koinInject<DeviceCapabilityProvider>()
    val isSystemApp = capabilityProvider.isSystemApp
    val rootMode by capabilityProvider.rootModeFlow.collectAsStateWithLifecycle()
    val shizukuMode by capabilityProvider.shizukuModeFlow.collectAsStateWithLifecycle()
    val shizukuAuthorized by capabilityProvider.shizukuAuthorizedFlow.collectAsStateWithLifecycle()
    val dhizukuAvailable by capabilityProvider.dhizukuAvailableFlow.collectAsStateWithLifecycle()
    val dhizukuAuthorized by capabilityProvider.dhizukuAuthorizedFlow.collectAsStateWithLifecycle()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)
    val showRootImplementationDialog = remember { mutableStateOf(false) }
    val showSmartAuthorizerSheet = remember { mutableStateOf(false) }
    var showNonAdbConfirmation by rememberSaveable { mutableStateOf(false) }

    if (showNonAdbConfirmation) {
        AlertDialog(
            onDismissRequest = { showNonAdbConfirmation = false },
            title = { Text(stringResource(R.string.lab_shizuku_non_adb_install)) },
            text = {
                Text(stringResource(R.string.lab_shizuku_non_adb_install_confirmation, context.packageName))
            },
            confirmButton = {
                TextButton(onClick = {
                    showNonAdbConfirmation = false
                    viewModel.dispatch(LabSettingsAction.LabChangeShizukuNonAdbInstall(true))
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNonAdbConfirmation = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showRootImplementationDialog.value) {
        RootImplementationSelectionDialog(
            currentSelection = uiState.labRootMode,
            onDismiss = { showRootImplementationDialog.value = false },
            onConfirm = { selectedImplementation ->
                showRootImplementationDialog.value = false
                // 1. Save the selected implementation
                viewModel.dispatch(
                    LabSettingsAction.LabChangeRootImplementation(
                        selectedImplementation,
                    ),
                )
                // 2. Enable the flash module feature
                viewModel.dispatch(LabSettingsAction.LabChangeRootModuleFlash(true))
            },
        )
    }

    val smartAuthorizerSummary = uiState.smartAuthorizerCandidates
        .filter { it.enabled }
        .joinToString("->") {
            smartAuthorizerDisplayName(it.authorizer, isSystemApp, context::getString)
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
                    Text(stringResource(R.string.lab))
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
            item { AppInfoTipCard(text = stringResource(R.string.lab_tip)) }
            item {
                SegmentedColumn(
                    title = stringResource(R.string.config_authorizer),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Authorizer,
                            title = stringResource(R.string.config_try_multiple_authorizers_on_install),
                            description = stringResource(R.string.config_try_multiple_authorizers_on_install_desc),
                            checked = uiState.tryMultipleAuthorizersOnInstall,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    LabSettingsAction.LabChangeTryMultipleAuthorizersOnInstall(it),
                                )
                            },
                        )
                    }
                    item(animatedVisibility = uiState.tryMultipleAuthorizersOnInstall) {
                        BaseWidget(
                            icon = AppIcons.Authorizer,
                            title = stringResource(R.string.config_smart_authorizer_fallback_list),
                            description = stringResource(
                                R.string.config_smart_authorizer_fallback_list_desc,
                                smartAuthorizerSummary,
                            ),
                            onClick = {
                                capabilityProvider.refreshPrivilegeStatus()
                                showSmartAuthorizerSheet.value = true
                            },
                        ) {}
                    }
                }
            }
            item {
                SegmentedColumn(
                    title = stringResource(R.string.config_authorizer_root),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Root,
                            title = stringResource(R.string.lab_module_flashing),
                            description = stringResource(R.string.lab_module_flashing_desc),
                            checked = uiState.labRootEnableModuleFlash,
                            onCheckedChange = { isChecking ->
                                if (isChecking) {
                                    showRootImplementationDialog.value = true
                                } else {
                                    viewModel.dispatch(
                                        LabSettingsAction.LabChangeRootModuleFlash(
                                            false,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    item(animatedVisibility = uiState.labRootEnableModuleFlash) {
                        LabRootImplementationWidget(viewModel)
                    }
                    item(animatedVisibility = uiState.labRootEnableModuleFlash) {
                        SwitchWidget(
                            icon = AppIcons.Terminal,
                            title = stringResource(R.string.lab_module_flashing_show_art),
                            description = stringResource(R.string.lab_module_flashing_show_art_desc),
                            checked = uiState.labRootShowModuleArt,
                            onCheckedChange = {
                                viewModel.dispatch(LabSettingsAction.LabChangeRootShowModuleArt(it))
                            },
                        )
                    }
                }
            }
            item {
                SegmentedColumn(
                    title = stringResource(R.string.lab_compatibility),
                ) {
                    item {
                        SwitchWidget(
                            icon = AppIcons.Authorizer,
                            title = stringResource(R.string.lab_shizuku_non_adb_install),
                            description = stringResource(R.string.lab_shizuku_non_adb_install_desc),
                            checked = uiState.labShizukuNonAdbInstall,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    showNonAdbConfirmation = true
                                } else {
                                    viewModel.dispatch(LabSettingsAction.LabChangeShizukuNonAdbInstall(false))
                                }
                            },
                        )
                    }
                    item {
                        SwitchWidget(
                            icon = AppIcons.Authorizer,
                            title = stringResource(R.string.lab_enable_abi_override),
                            description = stringResource(R.string.lab_enable_abi_override_desc),
                            checked = uiState.labEnableAbiOverride,
                            onCheckedChange = {
                                viewModel.dispatch(LabSettingsAction.LabChangeEnableAbiOverride(it))
                            },
                        )
                    }
                    item(animatedVisibility = uiState.labEnableAbiOverride) {
                        SwitchWidget(
                            icon = AppIcons.Authorizer,
                            title = stringResource(R.string.lab_try_different_architecture),
                            description = stringResource(R.string.lab_try_different_architecture_desc),
                            checked = uiState.labTryDifferentArchitecture,
                            onCheckedChange = {
                                viewModel.dispatch(LabSettingsAction.LabChangeTryDifferentArchitecture(it))
                            },
                        )
                    }
                }
            }
            item {
                SegmentedColumn(
                    title = stringResource(R.string.lab_unstable_features),
                ) {
                    if (AppConfig.isRespectPlatformInstallPolicyAvailable) {
                        item {
                            SwitchWidget(
                                icon = AppIcons.InstallRequester,
                                title = stringResource(R.string.lab_respect_platform_install_policy),
                                description = stringResource(R.string.lab_respect_platform_install_policy_desc),
                                checked = uiState.labRespectPlatformInstallPolicy,
                                onCheckedChange = {
                                    viewModel.dispatch(
                                        LabSettingsAction.LabChangeRespectPlatformInstallPolicy(it),
                                    )
                                },
                            )
                        }
                    }
                    item {
                        SwitchWidget(
                            icon = AppIcons.InstallRequester,
                            title = stringResource(R.string.lab_magicos_auto_approve_fix),
                            description = stringResource(R.string.lab_magicos_auto_approve_fix_desc),
                            checked = uiState.labMagicOsAutoApproveFix,
                            onCheckedChange = {
                                viewModel.dispatch(
                                    LabSettingsAction.LabChangeMagicOsAutoApproveFix(it),
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (showSmartAuthorizerSheet.value) {
        ModalBottomSheet(
            onDismissRequest = { showSmartAuthorizerSheet.value = false },
        ) {
            WindowNavigationEventBridge()
            SmartAuthorizerBottomSheet(
                candidates = uiState.smartAuthorizerCandidates,
                rootMode = rootMode,
                shizukuMode = shizukuMode,
                shizukuAuthorized = shizukuAuthorized,
                dhizukuAvailable = dhizukuAvailable,
                dhizukuAuthorized = dhizukuAuthorized,
                isSystemApp = isSystemApp,
                onCandidatesChange = {
                    viewModel.dispatch(LabSettingsAction.LabChangeSmartAuthorizerCandidates(it))
                },
            )
        }
    }
}

@Composable
private fun SmartAuthorizerBottomSheet(
    candidates: List<SmartAuthorizerCandidate>,
    rootMode: RootMode,
    shizukuMode: ShizukuMode,
    shizukuAuthorized: Boolean,
    dhizukuAvailable: Boolean,
    dhizukuAuthorized: Boolean,
    isSystemApp: Boolean,
    onCandidatesChange: (List<SmartAuthorizerCandidate>) -> Unit,
) {
    val context = LocalContext.current
    var sheetCandidates by remember { mutableStateOf(candidates) }

    LaunchedEffect(candidates) {
        if (sheetCandidates != candidates) {
            sheetCandidates = candidates
        }
    }

    fun updateCandidates(next: List<SmartAuthorizerCandidate>) {
        sheetCandidates = next
        onCandidatesChange(next)
    }

    fun toggleCandidate(candidate: SmartAuthorizerCandidate, enabled: Boolean) {
        if (!enabled && candidate.enabled && sheetCandidates.count { it.enabled } <= 1) {
            context.toast(R.string.config_smart_authorizer_must_choose_one)
            return
        }
        updateCandidates(sheetCandidates.toggle(candidate.authorizer, enabled))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.config_try_multiple_authorizers_on_install),
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.headlineSmall,
        )
        AppInfoTipCard(
            text = stringResource(R.string.config_smart_authorizer_fallback_list_tip),
            noPadding = true,
        )
        DraggableList(
            items = sheetCandidates,
            itemKey = { it.authorizer.value },
            itemName = {
                smartAuthorizerDisplayName(it.authorizer, isSystemApp, context::getString)
            },
            itemDescription = {
                smartAuthorizerAvailabilityDescription(
                    authorizer = it.authorizer,
                    rootMode = rootMode,
                    shizukuMode = shizukuMode,
                    shizukuAuthorized = shizukuAuthorized,
                    dhizukuAvailable = dhizukuAvailable,
                    dhizukuAuthorized = dhizukuAuthorized,
                    isSystemApp = isSystemApp,
                    getString = context::getString,
                )
            },
            itemLeadingIcon = { smartAuthorizerIcon(it.authorizer) },
            onMove = { from, to ->
                updateCandidates(sheetCandidates.move(from, to))
            },
            onItemClick = { candidate ->
                toggleCandidate(candidate, !candidate.enabled)
            },
            noContentTitle = stringResource(R.string.config_authorizer),
            noContentDescription = stringResource(R.string.config_add_one_to_get_started),
            trailingContent = { candidate ->
                Checkbox(
                    checked = candidate.enabled,
                    onCheckedChange = { checked ->
                        toggleCandidate(candidate, checked)
                    },
                    modifier = Modifier.clearAndSetSemantics {},
                )
            },
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}

private fun smartAuthorizerDisplayName(authorizer: Authorizer, isSystemApp: Boolean, getString: (Int) -> String): String = if (authorizer == Authorizer.None) {
    getString(
        if (isSystemApp) {
            R.string.working_status_system_installer
        } else {
            R.string.config_authorizer_none
        },
    )
} else {
    getString(authorizer.displayNameRes)
}

@Composable
private fun smartAuthorizerIcon(authorizer: Authorizer): ImageVector = when (authorizer) {
    Authorizer.None -> AppIcons.None
    Authorizer.Root -> AppIcons.Root
    Authorizer.Shizuku -> ImageVector.vectorResource(R.drawable.ic_shizuku)
    Authorizer.Dhizuku -> AppIcons.InstallAllowRestrictedPermissions
    else -> AppIcons.Authorizer
}

private fun smartAuthorizerAvailabilityDescription(
    authorizer: Authorizer,
    rootMode: RootMode,
    shizukuMode: ShizukuMode,
    shizukuAuthorized: Boolean,
    dhizukuAvailable: Boolean,
    dhizukuAuthorized: Boolean,
    isSystemApp: Boolean,
    getString: (Int) -> String,
): String = when (authorizer) {
    Authorizer.Root -> if (rootMode != RootMode.None) {
        "${getString(R.string.available)} (${rootMode.name})"
    } else {
        getString(R.string.unavailable)
    }

    Authorizer.Shizuku -> when {
        shizukuAuthorized -> "${getString(R.string.activate)} (${shizukuMode.desc})"
        shizukuMode != ShizukuMode.NONE -> getString(R.string.shizuku_not_authorized)
        else -> getString(R.string.shizuku_not_available)
    }

    Authorizer.Dhizuku -> when {
        dhizukuAuthorized -> getString(R.string.activate)
        dhizukuAvailable -> getString(R.string.dhizuku_not_authorized)
        else -> getString(R.string.dhizuku_not_available)
    }

    Authorizer.None -> getString(
        if (isSystemApp) {
            R.string.working_status_system_installer_desc
        } else {
            R.string.working_status_none_authorizer_desc
        },
    )

    else -> authorizer.value
}

private fun List<SmartAuthorizerCandidate>.move(from: Int, to: Int): List<SmartAuthorizerCandidate> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply {
        val item = removeAt(from)
        add(to, item)
    }
}

private fun List<SmartAuthorizerCandidate>.toggle(authorizer: Authorizer, enabled: Boolean): List<SmartAuthorizerCandidate> = map { candidate ->
    if (candidate.authorizer == authorizer) {
        candidate.copy(enabled = enabled)
    } else {
        candidate
    }
}

/**
 * Widget for selecting the Root Implementation (Magisk/KernelSU/APatch).
 * Mimics the logic from MiuixRootImplementationDialog but uses DropDownMenuWidget.
 */
@Composable
private fun LabRootImplementationWidget(viewModel: LabSettingsViewModel) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val currentRootImpl = uiState.labRootMode

    val data = remember {
        mapOf(
            RootMode.Magisk to "Magisk",
            RootMode.KernelSU to "KernelSU",
            RootMode.APatch to "APatch",
        )
    }

    val options = data.values.toList()
    val keys = data.keys.toList()

    val selectedIndex = keys.indexOf(currentRootImpl).coerceAtLeast(0)

    DropDownMenuWidget(
        icon = AppIcons.RootMethod,
        title = stringResource(R.string.lab_module_select_root_impl),
        description = options.getOrNull(selectedIndex),
        choice = selectedIndex,
        data = options,
        onChoiceChange = { newIndex ->
            keys.getOrNull(newIndex)?.let { impl ->
                viewModel.dispatch(LabSettingsAction.LabChangeRootImplementation(impl))
            }
        },
    )
}
