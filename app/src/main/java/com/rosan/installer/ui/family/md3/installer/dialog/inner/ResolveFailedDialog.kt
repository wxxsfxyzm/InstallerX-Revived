// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.ui.family.md3.installer.components.ErrorTextBlock
import com.rosan.installer.ui.family.md3.installer.components.failedIcon
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel

@Composable
fun resolveFailedDialog(viewModel: InstallerViewModel): DialogParams {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentError = uiState.error

    return DialogParams(
        icon = DialogInnerParams(
            DialogParamsType.IconError.id,
            failedIcon,
        ),
        title = DialogInnerParams(
            DialogParamsType.InstallerResolveFailed.id,
        ) {
            Text(stringResource(R.string.installer_resolve_failed))
        },
        text = DialogInnerParams(
            DialogParamsType.InstallerResolveFailed.id,
            { ErrorTextBlock(currentError) },
        ),
        buttons = dialogButtons(
            DialogParamsType.ButtonsCancel.id,
        ) {
            val dismiss = LocalDialogDismiss.current
            listOf(
                DialogButton(stringResource(R.string.cancel)) {
                    dismiss(InstallerViewAction.Close)
                },
            )
        },
    )
}
