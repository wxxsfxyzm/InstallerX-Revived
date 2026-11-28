// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.runtime.Composable
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.feature.installer.InstallerViewModel

@Composable
fun readyDialog(viewModel: InstallerViewModel): DialogParams = DialogParams(
        /*        icon = DialogInnerParams(
                    DialogParamsType.IconWorking.id, workingIcon
                ), title = DialogInnerParams(
                    DialogParamsType.InstallerReady.id,
                ) {
                    Text(stringResource(R.string.installer_ready))
                }, buttons = DialogButtons(
                    DialogParamsType.ButtonsCancel.id
                ) {
                    listOf(
                        DialogButton(stringResource(R.string.cancel)) {
                            viewModel.dispatch(DialogViewAction.Close)
                        }
                    )
                }*/
)
