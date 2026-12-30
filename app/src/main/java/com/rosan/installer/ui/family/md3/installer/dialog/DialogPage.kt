// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.domain.session.repository.InstallerSessionRepository
import com.rosan.installer.ui.family.md3.installer.components.PositionDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.ModuleInstallSheetContent
import com.rosan.installer.ui.feature.common.InstallerEventCollector
import com.rosan.installer.ui.feature.installer.InstallerStage
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.md3.theme.Material3InstallerTheme
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.LocalInstallerColorScheme
import com.rosan.installer.ui.theme.dynamicColorScheme
import com.rosan.installer.ui.util.WindowBlurEffect
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import top.yukonga.miuix.kmp.nav.gesture.WindowNavigationEventBridge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogPage(session: InstallerSessionRepository, viewModel: InstallerViewModel = koinViewModel { parametersOf(session) }) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stage = uiState.stage
    val viewSettings = uiState.viewSettings
    val temporarySeedColor = uiState.seedColor
    val useBlur = viewSettings.useBlur

    val globalColorScheme = InstallerTheme.colorScheme
    val isDark = InstallerTheme.isDark
    val paletteStyle = InstallerTheme.paletteStyle
    val colorSpec = InstallerTheme.colorSpec

    val activeColorScheme = remember(temporarySeedColor, globalColorScheme, isDark, paletteStyle) {
        temporarySeedColor?.let {
            dynamicColorScheme(
                keyColor = it,
                isDark = isDark,
                style = paletteStyle,
                colorSpec = colorSpec,
            )
        } ?: globalColorScheme
    }

    LaunchedEffect(session.id) {
        viewModel.dispatch(InstallerViewAction.CollectSession(session))
    }

    InstallerEventCollector(viewModel)

    // The action that ends the dialog. While it is set, the dialog plays its exit animation first.
    var pendingAction by remember(session.id) { mutableStateOf<InstallerViewAction?>(null) }
    val dismiss: (InstallerViewAction) -> Unit = remember(session.id) {
        { action -> if (pendingAction == null) pendingAction = action }
    }
    val coroutineScope = rememberCoroutineScope()

    CompositionLocalProvider(
        LocalInstallerColorScheme provides activeColorScheme,
    ) {
        Material3InstallerTheme(colorScheme = activeColorScheme) {
            val colorScheme = InstallerTheme.colorScheme
            // Handle InstallingModule state: Show ModalBottomSheet
            if (stage is InstallerStage.InstallingModule) {
                // Do NOT create a local variable for isDismissible here.
                // Capturing a changing local variable causes the lambda below to change,
                // which forces rememberModalBottomSheetState to recreate the state, resetting the sheet.

                val sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(
                        SheetValue.Hidden,
                        SheetValue.Expanded,
                    ),
                    confirmValueChange = { sheetValue ->
                        if (sheetValue == SheetValue.Hidden) {
                            viewModel.uiState.value.isDismissible
                        } else {
                            true
                        }
                    },
                )

                ModalBottomSheet(
                    onDismissRequest = {
                        if (uiState.isDismissible) {
                            viewModel.dispatch(InstallerViewAction.Close)
                        }
                    },
                    sheetState = sheetState,
                    containerColor = colorScheme.surfaceContainer,
                    contentColor = colorScheme.onSurface,
                ) {
                    WindowNavigationEventBridge()
                    val blurRadius = if (sheetState.targetValue == SheetValue.Expanded) 30 else 0
                    WindowBlurEffect(useBlur = useBlur, blurRadius = blurRadius)

                    ModuleInstallSheetContent(
                        rootMode = uiState.rootMode,
                        outputLines = stage.output,
                        isFinished = stage.isFinished,
                        onReboot = { viewModel.dispatch(InstallerViewAction.Reboot("")) },
                        onSoftReboot = { viewModel.dispatch(InstallerViewAction.Reboot("ksud_soft_reboot")) },
                        onClose = {
                            coroutineScope.launch {
                                try {
                                    sheetState.hide()
                                } finally {
                                    viewModel.dispatch(InstallerViewAction.Close)
                                }
                            }
                        },
                        colorScheme = colorScheme,
                    )
                }
            }
            // Handle other non-Ready states: Show standard PositionDialog
            else if (stage !is InstallerStage.Ready) {
                CompositionLocalProvider(LocalDialogDismiss provides dismiss) {
                    val params = dialogGenerateParams(viewModel)

                    PositionDialog(
                        visible = pendingAction == null,
                        onExitFinished = { pendingAction?.let(viewModel::dispatch) },
                        useBlur = useBlur,
                        onDismissRequest = {
                            val currentUiState = viewModel.uiState.value
                            val currentStage = currentUiState.stage

                            if (currentUiState.isDismissible) {
                                // If we are in the confirmation stage and the user taps outside (scrim) or swipes back
                                if (currentStage is InstallerStage.InstallConfirm) {
                                    dismiss(InstallerViewAction.ApproveSession(currentStage.sessionId, false))
                                    return@PositionDialog
                                }

                                // Normal dismissal logic for other stages
                                if (currentUiState.viewSettings.disableNotificationOnDismiss) {
                                    dismiss(InstallerViewAction.Close)
                                } else {
                                    dismiss(InstallerViewAction.Background)
                                }
                            }
                        },
                        centerIcon = dialogInnerWidget(params.icon),
                        centerTitle = dialogInnerWidget(params.title),
                        centerSubtitle = dialogInnerWidget(params.subtitle),
                        centerText = dialogInnerWidget(params.text),
                        centerContent = dialogInnerWidget(params.content),
                        centerButton = dialogInnerWidget(params.buttons),
                    )
                }
            }
        }
    }
}
