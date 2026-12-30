// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.ui.family.md3.installer.components.workingIcon
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel

@Composable
fun resolvingDialog(viewModel: InstallerViewModel) = DialogParams(
    icon = DialogInnerParams(
        DialogParamsType.IconWorking.id,
        workingIcon,
    ),
    title = DialogInnerParams(
        DialogParamsType.InstallerResolving.id,
    ) {
        Text(stringResource(R.string.installer_resolving))
    },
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
