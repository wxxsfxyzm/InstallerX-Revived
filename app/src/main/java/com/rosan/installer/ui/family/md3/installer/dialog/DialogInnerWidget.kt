// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.ui.family.md3.installer.dialog.inner.analyseFailedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.analysingDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installChoiceDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installCompletedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installConfirmDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installExtendedMenuDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installExtendedMenuSubMenuDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installFailedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installPrepareDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installSuccessDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installWaitingUnknownSourceDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.installingDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.preparingDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.readyDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.resolveFailedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.resolvingDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.unarchiveErrorDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.unarchiveFailedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.unarchiveReadyDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.unarchivingDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.uninstallFailedDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.uninstallReadyDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.uninstallSuccessDialog
import com.rosan.installer.ui.family.md3.installer.dialog.inner.uninstallingDialog
import com.rosan.installer.ui.feature.installer.InstallerStage
import com.rosan.installer.ui.feature.installer.InstallerViewModel

// change the content when the id been changed
@SuppressLint("UnusedContentLambdaTargetStateParameter")
fun dialogInnerWidget(params: DialogInnerParams): @Composable (() -> Unit)? = if (params.content == null) {
    null
} else {
    {
        params.content.invoke()
    }
}

@Composable
fun dialogGenerateParams(viewModel: InstallerViewModel): DialogParams {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    return when (val stage = uiState.stage) {
        is InstallerStage.Ready -> readyDialog(viewModel)

        is InstallerStage.Resolving -> resolvingDialog(viewModel)

        is InstallerStage.ResolveFailed -> resolveFailedDialog(viewModel)

        is InstallerStage.Preparing -> preparingDialog(viewModel)

        is InstallerStage.Analysing -> analysingDialog()

        is InstallerStage.AnalyseFailed -> analyseFailedDialog(viewModel)

        is InstallerStage.InstallChoice -> installChoiceDialog(viewModel)

        is InstallerStage.InstallPrepare -> installPrepareDialog(viewModel)

        is InstallerStage.InstallExtendedMenu -> installExtendedMenuDialog(viewModel)

        is InstallerStage.InstallExtendedSubMenu -> installExtendedMenuSubMenuDialog(viewModel)

        is InstallerStage.Installing -> installingDialog(viewModel)

        is InstallerStage.InstallWaitingUnknownSource -> installWaitingUnknownSourceDialog(viewModel)

        is InstallerStage.InstallSuccess -> installSuccessDialog(viewModel)

        is InstallerStage.InstallFailed -> installFailedDialog(viewModel)

        is InstallerStage.InstallCompleted -> installCompletedDialog(viewModel, stage.results)

        is InstallerStage.InstallConfirm -> installConfirmDialog(viewModel)

        is InstallerStage.InstallRetryDowngradeUsingUninstall -> installingDialog(viewModel)

        is InstallerStage.UninstallReady -> uninstallReadyDialog(viewModel)

        is InstallerStage.UninstallSuccess -> uninstallSuccessDialog(viewModel)

        is InstallerStage.UninstallFailed -> uninstallFailedDialog(viewModel)

        is InstallerStage.Uninstalling -> uninstallingDialog(viewModel)

        is InstallerStage.UninstallResolveFailed -> uninstallFailedDialog(viewModel)

        is InstallerStage.UnarchiveReady -> unarchiveReadyDialog(viewModel)

        is InstallerStage.Unarchiving -> unarchivingDialog()

        is InstallerStage.UnarchiveError -> unarchiveErrorDialog(viewModel)

        is InstallerStage.UnarchiveFailed -> unarchiveFailedDialog(viewModel)

        // when is exhaustive, so no need to handle the else case
        else -> readyDialog(viewModel)
    }
}
