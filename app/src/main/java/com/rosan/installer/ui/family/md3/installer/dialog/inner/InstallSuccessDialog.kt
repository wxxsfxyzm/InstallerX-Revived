// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.device.provider.DeviceCapabilityProvider
import com.rosan.installer.domain.engine.model.packageinfo.AppEntity
import com.rosan.installer.domain.privileged.usecase.OpenAppUseCase
import com.rosan.installer.domain.privileged.usecase.OpenAppUseCase.Companion.PRIVILEGED_START_TIMEOUT_MS
import com.rosan.installer.domain.privileged.usecase.OpenLSPosedUseCase
import com.rosan.installer.domain.settings.model.config.isPrivileged
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
fun installSuccessDialog(viewModel: InstallerViewModel): DialogParams {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val config = uiState.config
    val deviceCapabilityProvider: DeviceCapabilityProvider = koinInject()
    val currentPackageName = uiState.currentPackageName
    val coroutineScope = rememberCoroutineScope()
    val settings = uiState.viewSettings

    val openAppUseCase: OpenAppUseCase = koinInject()
    val openLSPosedUseCase: OpenLSPosedUseCase = koinInject()

    val packageName = currentPackageName ?: uiState.analysisResults.firstOrNull()?.packageName ?: ""
    val currentPackage = uiState.analysisResults.find { it.packageName == packageName }

    val selectedEntities = currentPackage?.appEntities
        ?.filter { it.selected }
        ?.map { it.app }
    val effectivePrimaryEntity = selectedEntities?.filterIsInstance<AppEntity.BaseEntity>()?.firstOrNull()
        ?: selectedEntities?.filterIsInstance<AppEntity.ModuleEntity>()?.firstOrNull()

    val isXposedModule =
        settings.detectXposedModule &&
            if (effectivePrimaryEntity is AppEntity.BaseEntity) effectivePrimaryEntity.isXposedModule else false
    val hasPrivilege = config.isPrivileged(deviceCapabilityProvider)

    val baseParams = installInfoDialog(
        viewModel = viewModel,
        onTitleExtraClick = {
            if (packageName.isNotEmpty()) {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            viewModel.dispatch(InstallerViewAction.Background)
        },
    )

    return baseParams.copy(
        text = DialogInnerParams(
            DialogParamsType.InstallerInstallSuccess.id,
        ) {
            Text(
                text = stringResource(R.string.installer_install_success),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        buttons = dialogButtons(
            DialogParamsType.InstallerInstallSuccess.id,
        ) {
            val dismiss = LocalDialogDismiss.current
            val launchIntent = remember(packageName) {
                if (packageName.isNotEmpty()) {
                    context.packageManager.getLaunchIntentForPackage(packageName)
                } else {
                    null
                }
            }

            buildList {
                if (launchIntent != null) {
                    add(
                        DialogButton(stringResource(R.string.open)) {
                            viewModel.dispatch(InstallerViewAction.PrepareClose)
                            coroutineScope.launch(Dispatchers.IO) {
                                val result = openAppUseCase(
                                    config = config,
                                    launchIntent = launchIntent,
                                )

                                when (result) {
                                    is OpenAppUseCase.Result.SuccessPrivileged -> {
                                        withContext(Dispatchers.Main) {
                                            viewModel.dispatch(InstallerViewAction.Close)
                                        }
                                    }

                                    is OpenAppUseCase.Result.FallbackRequired -> {
                                        withContext(Dispatchers.Main) {
                                            context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

                                            if (!hasPrivilege) {
                                                delay(settings.closeSessionCountDown * 1000L)
                                            } else {
                                                delay(PRIVILEGED_START_TIMEOUT_MS)
                                            }
                                            viewModel.dispatch(InstallerViewAction.Close)
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
                if (isXposedModule && settings.quickOpenLSPosed && hasPrivilege) {
                    add(
                        DialogButton(stringResource(R.string.open_lsposed)) {
                            viewModel.dispatch(InstallerViewAction.PrepareClose)
                            coroutineScope.launch(Dispatchers.IO) {
                                val success = openLSPosedUseCase(config)
                                if (success) {
                                    withContext(Dispatchers.Main) {
                                        viewModel.dispatch(InstallerViewAction.Close)
                                    }
                                }
                            }
                        },
                    )
                }
                add(
                    DialogButton(stringResource(R.string.finish)) {
                        dismiss(InstallerViewAction.Close)
                    },
                )
            }
        },
    )
}
