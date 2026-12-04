// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.settings.config.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.settings.model.config.Authorizer
import com.rosan.installer.domain.settings.model.config.DexoptMode
import com.rosan.installer.domain.settings.model.config.InstallMode
import com.rosan.installer.domain.settings.model.config.InstallReason
import com.rosan.installer.domain.settings.model.config.InstallRequesterMode
import com.rosan.installer.domain.settings.model.config.InstallerMode
import com.rosan.installer.domain.settings.model.config.PackageSource
import com.rosan.installer.domain.settings.model.config.ToastMode
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixSpinnerPreference
import com.rosan.installer.ui.feature.settings.config.edit.EditViewAction
import com.rosan.installer.ui.feature.settings.config.edit.EditViewModel
import com.rosan.installer.ui.feature.settings.config.edit.EditViewState
import com.rosan.installer.ui.feature.settings.config.edit.dhizukuAwareDescription
import com.rosan.installer.ui.miuix.widgets.MiuixHintTextField
import com.rosan.installer.ui.miuix.widgets.MiuixSwitchWidget
import com.rosan.installer.ui.util.isSystemPackageInstallerActive
import com.rosan.installer.ui.util.rememberHoistedTextFieldState
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MiuixDataNameWidget(
    state: EditViewState,
    dispatch: (EditViewAction) -> Unit,
    trailingContent: @Composable (() -> Unit) = {},
) {
    val nameState = rememberHoistedTextFieldState(state.data.name) {
        dispatch(EditViewAction.ChangeDataName(it))
    }
    MiuixHintTextField(
        state = nameState,
        labelText = stringResource(id = R.string.config_name),
        // Keep the view model's limit in the field, which owns the text, so rejected input never shows.
        inputTransformation = remember { InputTransformation.maxLengthReject(EditViewModel.MAX_NAME_LENGTH) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp)
            .focusable(),
    )
    trailingContent()
}

@Composable
fun MiuixDataDescriptionWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val descriptionState = rememberHoistedTextFieldState(state.data.description) {
        dispatch(EditViewAction.ChangeDataDescription(it))
    }
    MiuixHintTextField(
        state = descriptionState,
        labelText = stringResource(id = R.string.config_description),
        inputTransformation = remember { InputTransformation.maxLengthReject(EditViewModel.MAX_DESCRIPTION_LENGTH) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp)
            .focusable(),
    )
}

@Composable
fun MiuixDataAuthorizerWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val capabilityProvider = koinInject<DeviceCapabilityProvider>()

    val stateAuthorizer = state.data.authorizer
    val globalAuthorizer = state.globalAuthorizer

    val authorizers = remember(capabilityProvider.isSessionInstallSupported) {
        buildList {
            add(Authorizer.Global)

            if (capabilityProvider.isSessionInstallSupported) {
                add(Authorizer.None)
            }

            addAll(
                listOf(
                    Authorizer.Root,
                    Authorizer.Shizuku,
                    Authorizer.Dhizuku,
                    Authorizer.Customize,
                ),
            )
        }
    }

    val authorizerNames = authorizers.map { authorizer ->
        when (authorizer) {
            Authorizer.Global -> {
                // Dynamically resolve the global authorizer's name
                val globalName = if (globalAuthorizer == Authorizer.None && capabilityProvider.isSystemApp) {
                    stringResource(R.string.working_status_system_installer)
                } else {
                    stringResource(globalAuthorizer.displayNameRes)
                }
                stringResource(R.string.config_authorizer_global_desc, globalName)
            }

            Authorizer.None -> {
                // Check if it should be displayed as system installer
                if (capabilityProvider.isSystemApp) {
                    stringResource(R.string.working_status_system_installer)
                } else {
                    stringResource(authorizer.displayNameRes)
                }
            }

            else -> stringResource(authorizer.displayNameRes)
        }
    }

    val spinnerEntries = remember(authorizerNames) {
        authorizerNames.map { authorizerName ->
            DropdownItem(title = authorizerName)
        }
    }

    val selectedIndex = remember(stateAuthorizer, authorizers) {
        authorizers.indexOf(stateAuthorizer).coerceAtLeast(0)
    }

    InstallerMiuixSpinnerPreference(
        title = stringResource(R.string.config_authorizer),
        summary = stringResource(R.string.config_install_authorizer_desc),
        items = spinnerEntries,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { newIndex ->
            authorizers.getOrNull(newIndex)?.let { authorizer ->
                dispatch(EditViewAction.ChangeDataAuthorizer(authorizer))
            }
        },
    )
}

@Composable
fun MiuixDataCustomizeAuthorizerWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    if (!state.data.authorizerCustomize) return
    val textState = rememberHoistedTextFieldState(state.data.customizeAuthorizer) {
        dispatch(EditViewAction.ChangeDataCustomizeAuthorizer(it))
    }
    TextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 16.dp)
            .focusable(),
        state = textState,
        label = stringResource(id = R.string.config_authorizer_customize),
        useLabelAsPlaceholder = true,
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 8),
    )
}

@Composable
fun MiuixDataInstallModeWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val stateInstallMode = state.data.installMode
    val data = mapOf(
        InstallMode.Dialog to stringResource(R.string.config_install_mode_dialog),
        InstallMode.AutoDialog to stringResource(R.string.config_install_mode_auto_dialog),
        InstallMode.Notification to stringResource(R.string.config_install_mode_notification),
        InstallMode.AutoNotification to stringResource(R.string.config_install_mode_auto_notification),
        InstallMode.Ignore to stringResource(R.string.config_install_mode_ignore),
    )

    val spinnerEntries = remember(data) {
        data.values.map { modeName ->
            DropdownItem(title = modeName)
        }
    }

    val selectedIndex = remember(stateInstallMode, data) {
        data.keys.toList().indexOf(stateInstallMode).coerceAtLeast(0)
    }

    InstallerMiuixSpinnerPreference(
        title = stringResource(R.string.config_install_mode),
        items = spinnerEntries,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { newIndex ->
            data.keys.elementAtOrNull(newIndex)?.let { mode ->
                dispatch(EditViewAction.ChangeDataInstallMode(mode))
            }
        },
    )
}

@Composable
fun MiuixDataAutoApproveSessionWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit, onEnableRequest: () -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    val enabled = !isDhizuku && !state.labRespectPlatformInstallPolicy
    MiuixSwitchWidget(
        icon = AppIcons.InstallMode,
        title = stringResource(id = R.string.config_auto_approve_session),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(
                if (state.labRespectPlatformInstallPolicy) {
                    R.string.config_auto_approve_session_disabled_desc
                } else {
                    R.string.config_auto_approve_session_desc
                },
            ),
        ),
        enabled = enabled,
        checked = state.data.autoApproveSession,
        onCheckedChange = { checked ->
            if (checked) {
                onEnableRequest()
            } else {
                dispatch(EditViewAction.ChangeDataAutoApproveSession(false))
            }
        },
    )
}

@Composable
fun MiuixToastModeWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val currentMode = state.data.toastMode

    val data = mapOf(
        ToastMode.Disable to stringResource(R.string.config_toast_mode_disable),
        ToastMode.BackgroundOnly to stringResource(R.string.config_toast_mode_background_only),
        ToastMode.Always to stringResource(R.string.config_toast_mode_always),
    )

    val spinnerEntries = remember(data) {
        data.values.map { modeName ->
            DropdownItem(title = modeName)
        }
    }

    val selectedIndex = remember(currentMode, data) {
        data.keys.toList().indexOf(currentMode).coerceAtLeast(0)
    }

    InstallerMiuixSpinnerPreference(
        title = stringResource(R.string.config_install_show_toast),
        summary = stringResource(R.string.config_install_show_toast_desc),
        items = spinnerEntries,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { newIndex ->
            data.keys.elementAtOrNull(newIndex)?.let { mode ->
                dispatch(EditViewAction.ChangeDataToastMode(mode))
            }
        },
    )
}

@Composable
fun MiuixInstallReasonWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val enableCustomizeInstallReason = state.data.enableCustomizeInstallReason
    val enabled = !state.labRespectPlatformInstallPolicy
    val expanded = enabled && enableCustomizeInstallReason
    val currentInstallReason = if (state.labRespectPlatformInstallPolicy) {
        InstallReason.USER
    } else {
        state.data.installReason
    }

    val description = stringResource(
        id = if (enabled) {
            R.string.config_customize_install_reason_desc
        } else {
            R.string.config_customize_install_reason_disabled_desc
        },
    )

    Column {
        MiuixSwitchWidget(
            icon = AppIcons.InstallReason,
            title = stringResource(id = R.string.config_customize_install_reason),
            description = description,
            enabled = enabled,
            checked = expanded,
            onCheckedChange = {
                dispatch(EditViewAction.ChangeDataEnableCustomizeInstallReason(it))
            },
        )

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val data = mapOf(
                InstallReason.UNKNOWN to stringResource(R.string.config_install_reason_unknown),
                InstallReason.POLICY to stringResource(R.string.config_install_reason_policy),
                InstallReason.DEVICE_RESTORE to stringResource(R.string.config_install_reason_device_restore),
                InstallReason.DEVICE_SETUP to stringResource(R.string.config_install_reason_device_setup),
                InstallReason.USER to stringResource(R.string.config_install_reason_user),
            )

            val spinnerEntries = remember(data) {
                data.values.map { sourceName -> DropdownItem(title = sourceName) }
            }

            val selectedIndex = remember(currentInstallReason, data) {
                data.keys.toList().indexOf(currentInstallReason).coerceAtLeast(0)
            }

            InstallerMiuixSpinnerPreference(
                title = stringResource(R.string.config_install_reason),
                items = spinnerEntries,
                enabled = enabled,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = { newIndex ->
                    data.keys.elementAtOrNull(newIndex)?.let { reason ->
                        dispatch(EditViewAction.ChangeDataInstallReason(reason))
                    }
                },
            )
        }
    }
}

@Composable
fun MiuixDataPackageSourceWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val enableCustomizePackageSource = state.data.enableCustomizePackageSource
    val currentSource = state.data.packageSource
    val enabled = !state.labRespectPlatformInstallPolicy

    val description = when {
        state.labRespectPlatformInstallPolicy ->
            stringResource(R.string.config_customize_package_source_disabled_desc)

        else -> stringResource(id = R.string.config_customize_package_source_desc)
    }

    Column {
        MiuixSwitchWidget(
            title = stringResource(id = R.string.config_customize_package_source),
            description = description,
            checked = enableCustomizePackageSource,
            enabled = enabled,
            onCheckedChange = {
                dispatch(EditViewAction.ChangeDataEnableCustomizePackageSource(it))
            },
        )

        AnimatedVisibility(
            visible = enabled && enableCustomizePackageSource,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val data = mapOf(
                PackageSource.UNSPECIFIED to stringResource(R.string.config_package_source_unspecified),
                PackageSource.OTHER to stringResource(R.string.config_package_source_other),
                PackageSource.STORE to stringResource(R.string.config_package_source_store),
                PackageSource.LOCAL_FILE to stringResource(R.string.config_package_source_local_file),
                PackageSource.DOWNLOADED_FILE to stringResource(R.string.config_package_source_downloaded_file),
            )

            val spinnerEntries = remember(data) {
                data.values.map { sourceName -> DropdownItem(title = sourceName) }
            }

            val selectedIndex = remember(currentSource, data) {
                data.keys.toList().indexOf(currentSource).coerceAtLeast(0)
            }

            InstallerMiuixSpinnerPreference(
                title = stringResource(R.string.config_package_source),
                items = spinnerEntries,
                enabled = enabled,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = { newIndex ->
                    data.keys.elementAtOrNull(newIndex)?.let { source ->
                        dispatch(EditViewAction.ChangeDataPackageSource(source))
                    }
                },
            )
        }
    }
}

@Composable
fun MiuixDataInstallRequesterWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val stateData = state.data
    val currentMode = stateData.installRequesterMode
    val packageName = stateData.installRequester
    val uid = stateData.installRequesterUid
    val isError = stateData.errorInstallRequester

    val data = mapOf(
        InstallRequesterMode.Disable to stringResource(R.string.config_install_requester_mode_disable),
        InstallRequesterMode.Initiator to stringResource(R.string.config_installer_mode_initiator),
        InstallRequesterMode.Custom to stringResource(R.string.config_installer_mode_custom),
    )

    val spinnerEntries = remember(data) {
        data.values.map { modeName -> DropdownItem(title = modeName) }
    }

    val selectedIndex = remember(currentMode, data) {
        data.keys.toList().indexOf(currentMode).coerceAtLeast(0)
    }

    val description = if (currentMode == InstallRequesterMode.Custom) {
        if (isError) {
            stringResource(R.string.config_declare_install_requester_error_desc)
        } else {
            stringResource(R.string.config_declare_install_requester_desc)
        }
    } else {
        data[currentMode]
    }

    InstallerMiuixSpinnerPreference(
        title = stringResource(id = R.string.config_declare_install_requester),
        summary = description,
        items = spinnerEntries,
        selectedIndex = selectedIndex,
        onSelectedIndexChange = { newIndex ->
            data.keys.elementAtOrNull(newIndex)?.let { mode ->
                dispatch(EditViewAction.ChangeDataInstallRequesterMode(mode))
            }
        },
    )

    AnimatedVisibility(
        visible = currentMode == InstallRequesterMode.Custom,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            val textState = rememberHoistedTextFieldState(packageName) {
                dispatch(EditViewAction.ChangeDataInstallRequester(it))
            }
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 16.dp)
                    .focusable(),
                state = textState,
                colors = TextFieldDefaults.textFieldColors(
                    borderColor = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                ),
                label = stringResource(id = R.string.config_install_requester),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
            )

            val displayText = if (packageName.isNotEmpty()) {
                if (uid != null) "UID: $uid" else stringResource(R.string.config_error_package_not_found)
            } else {
                stringResource(R.string.config_error_package_name_empty)
            }

            val textColor = if (packageName.isNotEmpty() && uid == null) {
                MiuixTheme.colorScheme.error
            } else {
                MiuixTheme.colorScheme.onBackgroundVariant
            }

            Text(
                text = displayText,
                fontSize = MiuixTheme.textStyles.subtitle.fontSize,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
    }
}

@Composable
fun MiuixDataDeclareInstallerWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val stateAuthorizer = state.data.authorizer
    val globalAuthorizer = state.globalAuthorizer
    val currentMode = state.data.installerMode
    val capabilityProvider = koinInject<DeviceCapabilityProvider>()

    val isDhizuku = state.isDhizukuAuthorizerActive

    val description = state.dhizukuAwareDescription(
        when (currentMode) {
            InstallerMode.Self -> {
                val descRes = if (
                    isSystemPackageInstallerActive(
                        stateAuthorizer = stateAuthorizer,
                        globalAuthorizer = globalAuthorizer,
                        isSystemApp = capabilityProvider.isSystemApp,
                    )
                ) {
                    R.string.config_declare_installer_system_default_desc
                } else {
                    R.string.config_declare_installer_desc
                }
                stringResource(descRes)
            }

            InstallerMode.Initiator -> stringResource(R.string.config_installer_mode_initiator)

            InstallerMode.Custom -> stringResource(R.string.config_installer_mode_custom)
        },
    )

    Column {
        val data = mapOf(
            InstallerMode.Self to stringResource(R.string.config_installer_mode_self),
            InstallerMode.Initiator to stringResource(R.string.config_installer_mode_initiator),
            InstallerMode.Custom to stringResource(R.string.config_installer_mode_custom),
        )

        val spinnerEntries = remember(data) {
            data.values.map { modeName -> DropdownItem(title = modeName) }
        }

        val selectedIndex = remember(currentMode, data) {
            data.keys.toList().indexOf(currentMode).coerceAtLeast(0)
        }

        InstallerMiuixSpinnerPreference(
            title = stringResource(id = R.string.config_declare_installer),
            summary = description,
            items = spinnerEntries,
            enabled = !isDhizuku,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = { newIndex ->
                data.keys.elementAtOrNull(newIndex)?.let { mode ->
                    dispatch(EditViewAction.ChangeDataInstallerMode(mode))
                }
            },
        )

        AnimatedVisibility(
            visible = currentMode == InstallerMode.Custom && !isDhizuku,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            MiuixDataInstallerWidget(state, dispatch)
        }
    }
}

@Composable
fun MiuixDataInstallerWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val stateData = state.data
    val currentInstaller = stateData.installer
    val isError = stateData.errorInstaller

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        val textState = rememberHoistedTextFieldState(currentInstaller) {
            dispatch(EditViewAction.ChangeDataInstaller(it))
        }
        TextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 16.dp)
                .focusable(),
            state = textState,
            colors = TextFieldDefaults.textFieldColors(
                borderColor = if (isError) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
            ),
            label = stringResource(id = R.string.config_installer),
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
        )

        if (isError) {
            Text(
                text = stringResource(R.string.config_error_installer),
                fontSize = MiuixTheme.textStyles.subtitle.fontSize,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
        }
    }
}

@Composable
fun MiuixDataUserWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val enableCustomizeUser = state.data.enableCustomizeUser
    val targetUserId = state.data.targetUserId
    val availableUsers = state.availableUsers
    val isDhizuku = state.isDhizukuAuthorizerActive

    Column {
        MiuixSwitchWidget(
            title = stringResource(id = R.string.config_customize_user),
            description = stringResource(
                id = state.dhizukuAwareDescriptionRes(R.string.config_customize_user_desc),
            ),
            checked = enableCustomizeUser,
            enabled = !isDhizuku,
            onCheckedChange = {
                dispatch(EditViewAction.ChangeDataCustomizeUser(it))
            },
        )

        AnimatedVisibility(
            visible = enableCustomizeUser && !isDhizuku,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val spinnerEntries = remember(availableUsers) {
                availableUsers.values.map { userName -> DropdownItem(title = userName) }
            }

            val selectedIndex = remember(targetUserId, availableUsers) {
                availableUsers.keys.toList().indexOf(targetUserId).coerceAtLeast(0)
            }

            InstallerMiuixSpinnerPreference(
                title = stringResource(R.string.config_target_user),
                items = spinnerEntries,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = { newIndex ->
                    availableUsers.keys.elementAtOrNull(newIndex)?.let { userId ->
                        dispatch(EditViewAction.ChangeDataTargetUserId(userId))
                    }
                },
            )
        }
    }
}

@Composable
fun MiuixDataManualDexoptWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    val showDexoptOptions = state.data.enableManualDexopt && !isDhizuku

    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_manual_dexopt),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_manual_dexopt_desc),
        ),
        checked = state.data.enableManualDexopt,
        enabled = !isDhizuku,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDataEnableManualDexopt(it))
        },
    )

    AnimatedVisibility(
        visible = showDexoptOptions,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val currentMode = state.data.dexoptMode
        val data = mapOf(
            DexoptMode.Verify to stringResource(R.string.config_dexopt_mode_verify),
            DexoptMode.SpeedProfile to stringResource(R.string.config_dexopt_mode_speed_profile),
            DexoptMode.Speed to stringResource(R.string.config_dexopt_mode_speed),
            DexoptMode.Everything to stringResource(R.string.config_dexopt_mode_everything),
        )
        Column {
            MiuixSwitchWidget(
                title = stringResource(id = R.string.config_force_dexopt),
                description = stringResource(id = R.string.config_force_dexopt_desc),
                checked = state.data.forceDexopt,
                onCheckedChange = {
                    dispatch(EditViewAction.ChangeDataForceDexopt(it))
                },
            )

            val spinnerEntries = remember(data) {
                data.values.map { modeName ->
                    DropdownItem(title = modeName)
                }
            }

            val selectedIndex = remember(currentMode, data) {
                data.keys.toList().indexOf(currentMode).coerceAtLeast(0)
            }

            InstallerMiuixSpinnerPreference(
                title = stringResource(R.string.config_dexopt_mode),
                items = spinnerEntries,
                selectedIndex = selectedIndex,
                onSelectedIndexChange = { newIndex ->
                    data.keys.elementAtOrNull(newIndex)?.let { mode ->
                        dispatch(EditViewAction.ChangeDataDexoptMode(mode))
                    }
                },
            )
        }
    }
}

@Composable
fun MiuixDataAutoDeleteWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_auto_delete),
        description = stringResource(id = R.string.config_auto_delete_desc),
        checked = state.data.autoDelete,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDataAutoDelete(it))
        },
    )

    AnimatedVisibility(
        visible = state.data.autoDelete,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        MiuixSwitchWidget(
            title = stringResource(id = R.string.config_auto_delete_zip),
            description = stringResource(id = R.string.config_auto_delete_zip_desc),
            checked = state.data.autoDeleteZip,
            onCheckedChange = {
                dispatch(EditViewAction.ChangeDataZipAutoDelete(it))
            },
        )
    }
}

@Composable
fun MiuixDisplaySdkWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_display_sdk_version),
        description = stringResource(
            id = R.string.combined_description_format,
            stringResource(id = R.string.config_display_sdk_version_desc),
            stringResource(id = R.string.config_display_module_extra_info_desc),
        ),
        checked = state.data.displaySdk,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDisplaySdk(it))
        },
    )
}

@Composable
fun MiuixDisplaySizeWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_display_size),
        description = stringResource(id = R.string.config_display_size_desc),
        checked = state.data.displaySize,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDisplaySize(it))
        },
    )
}

@Composable
fun MiuixDataForAllUserWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_all_users),
        description = stringResource(id = R.string.config_all_users_desc),
        checked = state.data.forAllUser,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataForAllUser(it)) },
    )
}

@Composable
fun MiuixDataAllowTestOnlyWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_allow_test),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_allow_test_desc),
        ),
        enabled = !isDhizuku,
        checked = state.data.allowTestOnly,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDataAllowTestOnly(it))
        },
    )
}

@Composable
fun MiuixDataAllowDowngradeWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_allow_downgrade),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_allow_downgrade_desc),
        ),
        enabled = !isDhizuku,
        checked = state.data.allowDowngrade,
        onCheckedChange = {
            dispatch(EditViewAction.ChangeDataAllowDowngrade(it))
        },
    )
}

@Composable
fun MiuixDataBypassLowTargetSdkWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    MiuixSwitchWidget(
        icon = AppIcons.InstallBypassLowTargetSdk,
        title = stringResource(id = R.string.config_bypass_low_target_sdk),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_bypass_low_target_sdk_desc),
        ),
        enabled = !isDhizuku,
        checked = state.data.bypassLowTargetSdk,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataBypassLowTargetSdk(it)) },
    )
}

@Composable
fun MiuixDataAllowSigMismatchWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        icon = AppIcons.InstallAllowRestrictedPermissions,
        title = stringResource(id = R.string.config_allow_sig_mismatch),
        description = stringResource(id = R.string.config_allow_sig_mismatch_desc),
        checked = !state.data.allowSigMismatch,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowSigMismatch(!it)) },
    )
}

@Composable
fun MiuixDataAllowSigUnknownWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val description = buildString {
        append(stringResource(id = R.string.config_allow_sig_unknown_desc))
        if (state.allowInternetAccess) {
            append('\n')
            append(stringResource(id = R.string.config_allow_sig_unknown_http_lightweight_desc))
        }
    }
    MiuixSwitchWidget(
        icon = AppIcons.InstallAllowRestrictedPermissions,
        title = stringResource(id = R.string.config_allow_sig_unknown),
        description = description,
        checked = !state.data.allowSigUnknown,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowSigUnknown(!it)) },
    )
}

@Composable
fun MiuixDataAllowAllRequestedPermissionsWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_grant_all_permissions),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_grant_all_permissions_desc),
        ),
        enabled = !isDhizuku,
        checked = state.data.allowAllRequestedPermissions,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataAllowAllRequestedPermissions(it)) },
    )
}

@Composable
fun MiuixRequestUpdateOwnershipWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    val isDhizuku = state.isDhizukuAuthorizerActive
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_request_update_ownership),
        description = stringResource(
            id = state.dhizukuAwareDescriptionRes(R.string.config_request_update_ownership_desc),
        ),
        enabled = !isDhizuku,
        checked = state.data.requestUpdateOwnership,
        onCheckedChange = { dispatch(EditViewAction.ChangeDataRequestUpdateOwnership(it)) },
    )
}

@Composable
fun MiuixDataSplitChooseAllWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_split_choose_all),
        description = stringResource(id = R.string.config_split_choose_all_desc),
        checked = state.data.splitChooseAll,
        onCheckedChange = { dispatch(EditViewAction.ChangeSplitChooseAll(it)) },
    )
}

@Composable
fun MiuixDataApkChooseAllWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.config_apk_choose_all),
        description = stringResource(id = R.string.config_apk_choose_all_desc),
        checked = state.data.apkChooseAll,
        onCheckedChange = { dispatch(EditViewAction.ChangeApkChooseAll(it)) },
    )
}

@Composable
fun MiuixDataRequireBiometricAuthWidget(state: EditViewState, dispatch: (EditViewAction) -> Unit) {
    MiuixSwitchWidget(
        title = stringResource(id = R.string.installer_settings_require_biometric_auth),
        description = stringResource(id = R.string.installer_settings_require_biometric_auth_desc),
        checked = state.data.requireBiometricAuth,
        onCheckedChange = { dispatch(EditViewAction.ChangeRequireBiometricAuth(it)) },
    )
}
