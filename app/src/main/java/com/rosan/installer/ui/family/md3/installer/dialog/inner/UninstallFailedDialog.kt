// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.ui.family.md3.installer.components.ErrorTextBlock
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel

/**
 * Displays an error dialog when an uninstallation fails.
 * It shows the app info, the specific error, and provides actions to retry or close.
 *
 * This implementation is modeled after InstallFailedDialog.
 */
@Composable
fun uninstallFailedDialog(viewModel: InstallerViewModel): DialogParams {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentError = uiState.error
    // Use the shared uninstallInfoDialog to get the base layout.
    // Provide a click handler to open the app's system settings page,
    // which is useful for debugging a failed uninstall.
    val baseParams = uninstallInfoDialog(
        viewModel = viewModel,
        onTitleExtraClick = {},
    )

    // Override the text and buttons sections to display the error and provide relevant actions.
    return baseParams.copy(
        text = DialogInnerParams(
            DialogParamsType.InstallerUninstallFailed.id,
        ) {
            // Reuse the ErrorTextBlock to display the exception message from the installer repository.
            // No intelligent suggestions are added here, keeping it focused on displaying the error.
            ErrorTextBlock(currentError)
        },
        buttons = dialogButtons(
            DialogParamsType.InstallerUninstallFailed.id,
        ) {
            val dismiss = LocalDialogDismiss.current
            listOf(
                // A "Close" button dismisses the dialog.
                DialogButton(stringResource(R.string.close)) {
                    dismiss(InstallerViewAction.Close)
                },
            )
        },
    )
}
