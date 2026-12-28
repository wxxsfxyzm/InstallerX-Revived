// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.installer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.engine.exception.ModuleInstallException
import com.rosan.installer.domain.engine.model.install.MmzSelectionMode
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.engine.model.source.DataType
import com.rosan.installer.domain.session.model.ConfirmationRequestType
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.family.miuix.installer.components.InstallerSheet
import com.rosan.installer.ui.family.miuix.installer.components.InstallerSheetGlassMenuButton
import com.rosan.installer.ui.family.miuix.installer.components.InstallerSheetIconButton
import com.rosan.installer.ui.family.miuix.installer.components.rememberAppInfoState
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallChoiceContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallCompletedContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallConfirmContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallExtendedMenuContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallFailedContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallModuleContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallPrepareContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallPreparePermissionContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallPreparingContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallSuccessContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.InstallingContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.LoadingContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.NonInstallFailedContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.PrepareSettingsContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UnarchiveErrorContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UnarchivePrepareContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UninstallFailedContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UninstallPrepareContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UninstallSuccessContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.UninstallingContent
import com.rosan.installer.ui.family.miuix.installer.sheetcontent.unarchiveErrorTitle
import com.rosan.installer.ui.feature.common.InstallerEventCollector
import com.rosan.installer.ui.feature.installer.InstallerStage
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.feature.installer.rememberUnknownSourcePermissionActionVisible
import com.rosan.installer.ui.miuix.icons.AppMiuixIcons
import com.rosan.installer.ui.miuix.theme.rememberMiuixThemeController
import com.rosan.installer.ui.miuix.widgets.DropdownItem
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.LocalInstallerColorScheme
import com.rosan.installer.ui.theme.dynamicColorScheme
import com.rosan.installer.ui.util.WindowBlurEffect
import com.rosan.installer.ui.util.getSupportTitle
import com.rosan.installer.ui.util.isWindowBlurActive
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import top.yukonga.miuix.kmp.basic.DropdownItem as GlassMenuItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

@SuppressLint("UnusedContentLambdaTargetStateParameter")
@Composable
fun MiuixInstallerPage(
    session: InstallerSessionRepository,
    viewModel: InstallerViewModel = koinViewModel { parametersOf(session) },
) {
    val context = LocalContext.current
    val showBottomSheet = remember { mutableStateOf(true) }
    val pendingDismissAction = remember { mutableStateOf<(() -> Unit)?>(null) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stage = uiState.stage
    val settings = uiState.viewSettings
    val showSettings = uiState.showMiuixSheetRightActionSettings
    val showPermissions = uiState.showMiuixPermissionList
    val temporarySeedColor = uiState.seedColor
    val currentPackageName = uiState.currentPackageName
    val displayIcons = uiState.displayIcons
    val error = uiState.error

    val globalSeedColor = InstallerTheme.seedColor
    val useMiuixMonet = InstallerTheme.useMiuixMonet
    val useDynamicColor = InstallerTheme.useDynamicColor
    val isDark = InstallerTheme.isDark
    val paletteStyle = InstallerTheme.paletteStyle
    val colorSpec = InstallerTheme.colorSpec
    val globalColorScheme = InstallerTheme.colorScheme

    val activeSeedColor = temporarySeedColor ?: globalSeedColor
    val activeMd3ColorScheme = remember(activeSeedColor, globalColorScheme, isDark, paletteStyle) {
        temporarySeedColor?.let {
            dynamicColorScheme(keyColor = it, isDark = isDark, style = paletteStyle, colorSpec = colorSpec)
        } ?: globalColorScheme
    }

    val analysisResults = uiState.analysisResults
    val sourceType = analysisResults.firstOrNull()?.appEntities?.firstOrNull()?.app?.sourceType ?: DataType.NONE
    var selectionMode by remember(session.id, sourceType) { mutableStateOf(MmzSelectionMode.INITIAL_CHOICE) }
    var preparedFromTypeChoice by remember(session.id, sourceType) { mutableStateOf(false) }
    var returnedToTypeChoice by remember(session.id, sourceType) { mutableStateOf(false) }
    val isApkChoice = sourceType == DataType.MIXED_MODULE_ZIP && selectionMode == MmzSelectionMode.APK_CHOICE
    val packageName = currentPackageName ?: analysisResults.firstOrNull()?.packageName ?: ""
    val appInfoState = rememberAppInfoState(
        analysisResults = analysisResults,
        currentPackageName = currentPackageName,
        displayIcons = displayIcons,
    )

    LaunchedEffect(session.id) {
        viewModel.dispatch(InstallerViewAction.CollectSession(session))
    }

    InstallerEventCollector(viewModel)

    val sheetTitle = when (stage) {
        is InstallerStage.Preparing -> stringResource(R.string.installer_preparing)

        is InstallerStage.InstallWaitingUnknownSource -> stringResource(R.string.installer_waiting_unknown_source)

        is InstallerStage.InstallChoice -> sourceType.getSupportTitle()

        is InstallerStage.InstallExtendedMenu -> stringResource(R.string.config_label_install_options)

        is InstallerStage.InstallPrepare -> when {
            showSettings -> stringResource(R.string.installer_settings)

            showPermissions -> stringResource(R.string.permission_list)

            else -> stringResource(
                if (viewModel.isInstallingModule) {
                    R.string.installer_install_module
                } else {
                    R.string.installer_install_app
                },
            )
        }

        is InstallerStage.InstallingModule -> if (stage.isFinished) {
            stringResource(R.string.installer_install_complete)
        } else {
            stringResource(R.string.installer_installing_module)
        }

        is InstallerStage.InstallConfirm -> stringResource(
            when (stage.requestType) {
                ConfirmationRequestType.PRE_APPROVAL -> R.string.installer_install_pre_approval
                ConfirmationRequestType.PERMISSIONS -> R.string.installer_permissions_confirm
                ConfirmationRequestType.INSTALL -> R.string.installer_install_confirm
            },
        )

        is InstallerStage.Installing -> stringResource(R.string.installer_installing)

        is InstallerStage.InstallCompleted -> stringResource(R.string.installer_install_success)

        is InstallerStage.InstallSuccess -> stringResource(R.string.installer_install_success)

        is InstallerStage.InstallFailed -> stringResource(R.string.installer_install_failed)

        is InstallerStage.UninstallReady -> stringResource(
            if (uiState.uiUninstallInfo?.isArchived == true) R.string.uninstall_archive else R.string.installer_uninstall_app,
        )

        is InstallerStage.Uninstalling -> stringResource(R.string.installer_uninstalling)

        is InstallerStage.UninstallSuccess -> stringResource(R.string.uninstall_success_message)

        is InstallerStage.UninstallFailed -> stringResource(R.string.uninstall_failed_message)

        is InstallerStage.UnarchiveReady -> stringResource(R.string.unarchive_restore)

        is InstallerStage.Unarchiving -> stringResource(R.string.unarchive_restoring)

        is InstallerStage.UnarchiveError -> unarchiveErrorTitle(stage.status, stage.installerLabel)

        is InstallerStage.UnarchiveFailed -> stringResource(R.string.unarchive_failed)

        is InstallerStage.AnalyseFailed -> stringResource(R.string.installer_analyse_failed)

        is InstallerStage.ResolveFailed -> stringResource(R.string.installer_resolve_failed)

        is InstallerStage.Resolving -> stringResource(R.string.installer_resolving)

        is InstallerStage.Analysing -> stringResource(R.string.installer_analysing)

        else -> stringResource(R.string.loading)
    }

    fun dismissSheet(afterDismiss: () -> Unit) {
        pendingDismissAction.value = afterDismiss
        showBottomSheet.value = false
    }

    val closeSheet: () -> Unit = {
        dismissSheet {
            viewModel.dispatch(InstallerViewAction.Close)
        }
    }

    val backToTypeChoice: () -> Unit = {
        // Clear the previous branch's selection before offering the other installation type.
        viewModel.dispatch(InstallerViewAction.SetApkSelection(false))
        analysisResults.flatMap { it.appEntities }
            .filter { it.selected && it.app is AppEntity.ModuleEntity }
            .forEach { entity ->
                viewModel.dispatch(InstallerViewAction.ToggleSelection(entity.app.packageName, entity, true))
            }
        selectionMode = MmzSelectionMode.INITIAL_CHOICE
        preparedFromTypeChoice = false
        returnedToTypeChoice = true
        if (stage !is InstallerStage.InstallChoice) {
            viewModel.dispatch(InstallerViewAction.InstallChoice)
        }
    }

    CompositionLocalProvider(
        LocalInstallerColorScheme provides activeMd3ColorScheme,
    ) {
        MiuixTheme(
            controller = rememberMiuixThemeController(
                config = InstallerTheme.colorConfig.copy(
                    seedColor = activeSeedColor,
                    useDynamicColor = useDynamicColor && temporarySeedColor == null,
                ),
                useMonet = useMiuixMonet,
            ),
        ) {
            val translucentSheet = InstallerTheme.useMiuixOs4 &&
                settings.labTranslucentInstallSheet &&
                isWindowBlurActive(settings.useBlur)
            InstallerSheet(
                show = showBottomSheet.value, // Always true as long as this page is composed.
                startAction = {
                    when (stage) {
                        is InstallerStage.Preparing,
                        is InstallerStage.InstallWaitingUnknownSource,
                        -> {
                            InstallerSheetIconButton(
                                icon = AppMiuixIcons.Close,
                                contentDescription = stringResource(R.string.back),
                                onClick = {
                                    dismissSheet {
                                        viewModel.dispatch(InstallerViewAction.Cancel)
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallChoice -> {
                            if (isApkChoice) {
                                InstallerSheetIconButton(
                                    icon = AppMiuixIcons.Back,
                                    contentDescription = stringResource(R.string.back),
                                    onClick = backToTypeChoice,
                                )
                            } else if (uiState.navigatedFromPrepareToChoice && !returnedToTypeChoice) {
                                // Came from Prepare (re-selecting splits) -> Show Back icon, go back to Prepare
                                InstallerSheetIconButton(
                                    icon = AppMiuixIcons.Back,
                                    contentDescription = stringResource(R.string.back),
                                    onClick = { viewModel.dispatch(InstallerViewAction.InstallPrepare) },
                                )
                            } else {
                                // Initial choice or other origin -> Show Cancel icon, force close
                                InstallerSheetIconButton(
                                    icon = AppMiuixIcons.Close,
                                    contentDescription = stringResource(R.string.back),
                                    onClick = closeSheet,
                                )
                            }
                        }

                        is InstallerStage.InstallConfirm -> {
                            InstallerSheetIconButton(
                                icon = AppMiuixIcons.Close,
                                contentDescription = stringResource(R.string.back),
                                onClick = {
                                    if (uiState.isConfirmationSubmitting) return@InstallerSheetIconButton
                                    if (stage.isSelfSession) {
                                        viewModel.dispatch(InstallerViewAction.ApproveSession(stage.sessionId, false))
                                    } else {
                                        dismissSheet {
                                            viewModel.dispatch(InstallerViewAction.ApproveSession(stage.sessionId, false))
                                        }
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallCompleted,
                        is InstallerStage.InstallFailed,
                        is InstallerStage.InstallSuccess,
                        is InstallerStage.UninstallReady,
                        is InstallerStage.UninstallSuccess,
                        is InstallerStage.UninstallFailed,
                        is InstallerStage.UnarchiveReady,
                        is InstallerStage.UnarchiveError,
                        is InstallerStage.UnarchiveFailed,
                        is InstallerStage.AnalyseFailed,
                        is InstallerStage.ResolveFailed,
                        -> {
                            InstallerSheetIconButton(
                                icon = AppMiuixIcons.Close,
                                contentDescription = stringResource(R.string.back),
                                onClick = {
                                    if (uiState.isDismissible) {
                                        dismissSheet {
                                            viewModel.dispatch(InstallerViewAction.Close)
                                        }
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallPrepare -> {
                            InstallerSheetIconButton(
                                icon = if (showSettings || showPermissions || preparedFromTypeChoice) AppMiuixIcons.Back else AppMiuixIcons.Close,
                                contentDescription = stringResource(R.string.back),
                                onClick = {
                                    if (showSettings) {
                                        viewModel.dispatch(InstallerViewAction.HideMiuixSheetRightActionSettings)
                                    } else if (showPermissions) {
                                        viewModel.dispatch(InstallerViewAction.HideMiuixPermissionList)
                                    } else if (preparedFromTypeChoice) {
                                        backToTypeChoice()
                                    } else {
                                        dismissSheet {
                                            viewModel.dispatch(InstallerViewAction.Close)
                                        }
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallExtendedMenu -> {
                            InstallerSheetIconButton(
                                icon = AppMiuixIcons.Back,
                                contentDescription = stringResource(R.string.back),
                                onClick = { viewModel.dispatch(InstallerViewAction.InstallPrepare) },
                            )
                        }

                        else -> {}
                    }
                },
                endAction = {
                    when (stage) {
                        is InstallerStage.InstallPrepare -> {
                            if (!showSettings && !showPermissions) {
                                InstallerSheetIconButton(
                                    icon = AppMiuixIcons.Settings,
                                    contentDescription = stringResource(R.string.installer_settings),
                                    onClick = { viewModel.dispatch(InstallerViewAction.ShowMiuixSheetRightActionSettings) },
                                )
                            } else {
                                Spacer(Modifier.size(48.dp))
                            }
                        }

                        is InstallerStage.InstallSuccess -> {
                            InstallerSheetIconButton(
                                icon = AppMiuixIcons.Info,
                                contentDescription = stringResource(R.string.installer_settings),
                                onClick = {
                                    if (packageName.isNotEmpty()) {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                            .setData(Uri.fromParts("package", packageName, null))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                    viewModel.dispatch(InstallerViewAction.Close)
                                },
                            )
                        }

                        is InstallerStage.InstallingModule -> {
                            // Only show the reboot menu when the installation is finished
                            if (stage.isFinished) {
                                RebootListPopup(
                                    rootMode = uiState.rootMode,
                                    onReboot = { reason ->
                                        viewModel.dispatch(InstallerViewAction.Reboot(reason))
                                    },
                                )
                            }
                        }

                        else -> {}
                    }
                },
                title = sheetTitle, // DYNAMIC TITLE
                allowDismiss = uiState.isDismissible,
                translucent = translucentSheet,
                onDismissFinished = {
                    val action = pendingDismissAction.value
                    pendingDismissAction.value = null
                    action?.invoke()
                },
                onDismissRequest = {
                    if (uiState.isDismissible) {
                        // If we are in the confirmation stage and the user taps outside or swipes back
                        if (stage is InstallerStage.InstallConfirm) {
                            dismissSheet {
                                viewModel.dispatch(InstallerViewAction.ApproveSession(stage.sessionId, false))
                            }
                            return@InstallerSheet
                        }

                        dismissSheet {
                            val disableNotif = settings.disableNotificationOnDismiss
                            val isModule = stage is InstallerStage.InstallingModule
                            val isUninstall =
                                stage is InstallerStage.UninstallReady || stage is InstallerStage.UninstallResolveFailed ||
                                    stage is InstallerStage.UninstallSuccess || stage is InstallerStage.UninstallFailed
                            val isUnarchive =
                                stage is InstallerStage.UnarchiveReady || stage is InstallerStage.UnarchiveError ||
                                    stage is InstallerStage.UnarchiveFailed

                            // 1. If it's a module install, OR uninstall OR the "disable notification" setting is on -> Close
                            // 2. Otherwise (including Preparing, Standard APK install) -> Background
                            val action = if (isModule || disableNotif || isUninstall || isUnarchive) {
                                InstallerViewAction.Close
                            } else {
                                InstallerViewAction.Background
                            }

                            viewModel.dispatch(action)
                        }
                    }
                },

            ) {
                val radius = when {
                    // Keep the blur until the sheet is gone, or sharp content shows through while it slides out.
                    // Same radius as the Miuix popup material; the system caps it at 150 px.
                    translucentSheet -> with(LocalDensity.current) { 60.dp.roundToPx() }

                    showBottomSheet.value -> 30

                    else -> 0
                }
                AnimatedContent(
                    targetState = radius,
                    label = "BlurTransition",
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 350)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 350))
                    },
                ) { targetState ->
                    WindowBlurEffect(useBlur = settings.useBlur, blurRadius = targetState)
                }

                // Using stage.javaClass instead of viewModel.state::class for stability
                AnimatedContent(
                    targetState = stage.javaClass,
                    label = "MiuixSheetContentAnimation",
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 150)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 150))
                    },
                ) { _ ->
                    when (stage) {
                        is InstallerStage.InstallConfirm -> {
                            InstallConfirmContent(
                                viewModel = viewModel,
                                onCancel = {
                                    if (stage.isSelfSession) {
                                        // INTERNAL INSTALL: Do not close the bottom sheet!
                                        // Dispatch the rejection, backend will wait for the abort exception
                                        // and then switch state to InstallFailed with the correct error message.
                                        viewModel.dispatch(
                                            InstallerViewAction.ApproveSession(stage.sessionId, false),
                                        )
                                    } else {
                                        dismissSheet {
                                            viewModel.dispatch(
                                                InstallerViewAction.ApproveSession(stage.sessionId, false),
                                            )
                                        }
                                    }
                                },
                                onConfirm = {
                                    // Do not close the bottom sheet here: external sessions may require
                                    // biometric auth first, and the backend closes the session on success.
                                    viewModel.dispatch(
                                        InstallerViewAction.ApproveSession(stage.sessionId, true),
                                    )
                                },
                            )
                        }

                        is InstallerStage.InstallChoice -> {
                            InstallChoiceContent(
                                viewModel = viewModel,
                                selectionMode = selectionMode,
                                onSelectionModeChange = { selectionMode = it },
                                onSelectMixedModuleType = { installAsModule ->
                                    preparedFromTypeChoice = true
                                    returnedToTypeChoice = false
                                    viewModel.dispatch(InstallerViewAction.SelectMixedModuleType(installAsModule))
                                },
                                onBackToTypeChoice = backToTypeChoice,
                                onCancel = closeSheet,
                            )
                        }

                        is InstallerStage.InstallExtendedMenu -> {
                            InstallExtendedMenuContent(
                                viewModel = viewModel,
                            )
                        }

                        is InstallerStage.Preparing -> {
                            InstallPreparingContent(
                                viewModel = viewModel,
                                onBackground = {
                                    dismissSheet {
                                        viewModel.dispatch(InstallerViewAction.Background)
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallWaitingUnknownSource -> {
                            val sourceAppLabel = stringResource(R.string.app_name)
                            val showPermissionAction = rememberUnknownSourcePermissionActionVisible(
                                isWaitingUnknownSource = true,
                            )
                            InstallPreparingContent(
                                viewModel = viewModel,
                                onBackground = {
                                    viewModel.dispatch(InstallerViewAction.RequestUnknownSourcePermission)
                                },
                                descriptionText = stringResource(R.string.installer_waiting_unknown_source_desc, sourceAppLabel),
                                buttonTextRes = R.string.suggestion_allow_unknown_source,
                                showButton = showPermissionAction,
                            )
                        }

                        is InstallerStage.InstallPrepare -> {
                            val prepareSubState = when {
                                showSettings -> "settings"
                                showPermissions -> "permissions"
                                else -> "prepare"
                            }

                            AnimatedContent(
                                targetState = prepareSubState,
                                label = "PrepareContentVsSettingsVsPermissions",
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(durationMillis = 150)) togetherWith
                                        fadeOut(animationSpec = tween(durationMillis = 150))
                                },
                            ) { subState ->
                                when (subState) {
                                    "settings" -> {
                                        PrepareSettingsContent(
                                            viewModel = viewModel,
                                        )
                                    }

                                    "permissions" -> {
                                        InstallPreparePermissionContent(
                                            viewModel = viewModel,
                                            onBack = { viewModel.dispatch(InstallerViewAction.HideMiuixPermissionList) },
                                        )
                                    }

                                    else -> { // "prepare"
                                        InstallPrepareContent(
                                            viewModel = viewModel,
                                            appInfo = appInfoState,
                                            onCancel = closeSheet,
                                            onInstall = {
                                                viewModel.dispatch(
                                                    InstallerViewAction.Install(
                                                        triggerAuth = true,
                                                        background = settings.autoSilentInstall && !viewModel.isInstallingModule,
                                                    ),
                                                )
                                            },
                                            onLongInstall = if (settings.longClickBackgroundInstall) {
                                                {
                                                    // Trigger install directly and background after auth unless installing a module
                                                    viewModel.dispatch(
                                                        InstallerViewAction.Install(
                                                            triggerAuth = true,
                                                            background = !viewModel.isInstallingModule,
                                                        ),
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        is InstallerStage.Installing -> {
                            InstallingContent(
                                stage = stage,
                                appInfo = appInfoState,
                                onButtonClick = {
                                    dismissSheet {
                                        viewModel.dispatch(InstallerViewAction.Background)
                                    }
                                },
                            )
                        }

                        is InstallerStage.InstallSuccess -> {
                            InstallSuccessContent(
                                appInfo = appInfoState,
                                viewModel = viewModel,
                                closeSessionCountDown = settings.closeSessionCountDown,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.InstallCompleted -> {
                            InstallCompletedContent(
                                results = stage.results,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.InstallFailed -> {
                            if (error is ModuleInstallException) {
                                NonInstallFailedContent(
                                    error = error,
                                    onClose = closeSheet,
                                )
                            } else {
                                InstallFailedContent(
                                    appInfo = appInfoState,
                                    viewModel = viewModel,
                                    onClose = closeSheet,
                                )
                            }
                        }

                        is InstallerStage.InstallingModule -> {
                            InstallModuleContent(
                                outputLines = stage.output,
                                isFinished = stage.isFinished,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.UninstallReady -> {
                            UninstallPrepareContent(
                                viewModel = viewModel,
                                onCancel = closeSheet,
                                onUninstall = { viewModel.dispatch(InstallerViewAction.Uninstall) },
                            )
                        }

                        is InstallerStage.Uninstalling -> {
                            UninstallingContent(viewModel = viewModel)
                        }

                        is InstallerStage.UninstallSuccess -> {
                            UninstallSuccessContent(viewModel = viewModel, onClose = closeSheet)
                        }

                        is InstallerStage.UninstallFailed -> {
                            UninstallFailedContent(
                                viewModel = viewModel,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.UnarchiveReady -> {
                            UnarchivePrepareContent(
                                appLabel = stage.appLabel,
                                installerLabel = stage.installerLabel,
                                onCancel = closeSheet,
                                onRestore = { viewModel.dispatch(InstallerViewAction.StartUnarchive) },
                            )
                        }

                        is InstallerStage.Unarchiving -> {
                            LoadingContent(statusText = stringResource(R.string.unarchive_restoring))
                        }

                        is InstallerStage.UnarchiveError -> {
                            UnarchiveErrorContent(
                                status = stage.status,
                                requiredBytes = stage.requiredBytes,
                                installerLabel = stage.installerLabel,
                                onClose = closeSheet,
                                onPrimaryAction = { viewModel.dispatch(InstallerViewAction.OpenUnarchiveErrorAction) },
                            )
                        }

                        is InstallerStage.UnarchiveFailed -> {
                            NonInstallFailedContent(
                                error = error,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.AnalyseFailed, is InstallerStage.ResolveFailed -> {
                            NonInstallFailedContent(
                                error = error,
                                onClose = closeSheet,
                            )
                        }

                        is InstallerStage.Resolving, is InstallerStage.Analysing -> {
                            LoadingContent(
                                statusText = if (stage is InstallerStage.Resolving) {
                                    stringResource(R.string.installer_resolving)
                                } else {
                                    stringResource(R.string.installer_analysing)
                                },
                            )
                        }

                        else -> {
                            LoadingContent(statusText = stringResource(R.string.loading))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RebootListPopup(rootMode: RootMode, onReboot: (String) -> Unit) {
    val context = LocalContext.current
    val options = remember(context, rootMode) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager?

        @Suppress("DEPRECATION")
        val isRebootingUserspaceSupported =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && powerManager?.isRebootingUserspaceSupported == true

        buildList {
            add(R.string.reboot to "")
            if (rootMode == RootMode.KernelSU) add(R.string.reboot_soft_reboot to "ksud_soft_reboot")
            if (isRebootingUserspaceSupported) add(R.string.reboot_userspace to "userspace")
            add(R.string.reboot_recovery to "recovery")
            add(R.string.reboot_bootloader to "bootloader")
            add(R.string.reboot_download to "download")
            add(R.string.reboot_edl to "edl")
        }
    }

    if (InstallerTheme.useMiuixOs4) {
        InstallerSheetGlassMenuButton(
            icon = AppMiuixIcons.Refresh,
            contentDescription = stringResource(R.string.reboot),
            items = options.map { (id, reason) ->
                GlassMenuItem(text = stringResource(id), onClick = { onReboot(reason) })
            },
        )
        return
    }

    var showPopup by remember { mutableStateOf(false) }
    InstallerSheetIconButton(
        icon = AppMiuixIcons.Refresh,
        contentDescription = stringResource(R.string.reboot),
        onClick = { showPopup = true },
        holdDownState = showPopup,
    )
    WindowListPopup(
        show = showPopup,
        popupPositionProvider = ListPopupDefaults.ContextMenuPositionProvider,
        alignment = PopupPositionProvider.Align.TopEnd,
        onDismissRequest = { showPopup = false },
    ) {
        ListPopupColumn {
            options.forEachIndexed { index, (id, reason) ->
                DropdownItem(
                    text = stringResource(id),
                    optionSize = options.size,
                    index = index,
                    onSelectedIndexChange = {
                        onReboot(reason)
                        showPopup = false
                    },
                )
            }
        }
    }
}
