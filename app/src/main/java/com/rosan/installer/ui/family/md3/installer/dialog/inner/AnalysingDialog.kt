// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rosan.installer.R
import com.rosan.installer.ui.family.md3.installer.components.workingIcon
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun analysingDialog() = DialogParams(
    icon = DialogInnerParams(
        DialogParamsType.IconWorking.id,
        workingIcon,
    ),
    title = DialogInnerParams(
        DialogParamsType.InstallerAnalysing.id,
    ) {
        Text(stringResource(R.string.installer_analysing))
    },
    buttons = dialogButtons(
        DialogParamsType.ButtonsCancel.id,
    ) {
        // disable the cancel button
        emptyList()
        /*listOf(DialogButton(stringResource(R.string.cancel)) {
            viewModel.dispatch(DialogViewAction.Close)
        })*/
    },
)
