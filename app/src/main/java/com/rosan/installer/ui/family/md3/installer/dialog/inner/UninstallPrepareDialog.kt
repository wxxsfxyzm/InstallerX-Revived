// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.core.bitmask.hasFlag
import com.rosan.installer.domain.engine.model.install.UninstallFlags
import com.rosan.installer.ui.core.icons.AppIcons
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.md3.widgets.chip.Chip

/**
 * Displays the initial confirmation screen for an uninstall operation.
 * It provides an option to keep app data, shown via an animated Chip.
 */
@Composable
fun uninstallReadyDialog(viewModel: InstallerViewModel): DialogParams {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uninstallFlags = uiState.config.uninstallFlags
    val isArchived = uiState.uiUninstallInfo?.isArchived == true

    // State to control the visibility of the animated chip.
    var showChips by remember { mutableStateOf(false) }

    // Use the shared info dialog and pass the click handler to toggle chip visibility.
    val baseParams = uninstallInfoDialog(
        viewModel = viewModel,
        onTitleExtraClick = { showChips = !showChips },
        showTitleExtra = !isArchived,
    )

    val deleteKeepData = uninstallFlags.hasFlag(UninstallFlags.DELETE_KEEP_DATA)
    val deleteAllUsers = uninstallFlags.hasFlag(UninstallFlags.DELETE_ALL_USERS)
    val deleteSystemApp = uninstallFlags.hasFlag(UninstallFlags.DELETE_SYSTEM_APP)

    // Override the 'text' and 'buttons' sections of the base parameters.
    return baseParams.copy(
        text = DialogInnerParams(DialogParamsType.InstallerUninstallReady.id) {
            if (isArchived) {
                Text(stringResource(R.string.uninstall_archive_message))
                return@DialogInnerParams
            }

            // Use AnimatedVisibility to show/hide the chip with animation.
            AnimatedVisibility(
                visible = showChips,
                enter = fadeIn() + expandVertically(), // Fade in + expand
                exit = fadeOut() + shrinkVertically(), // Fade out + shrink
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip(
                        selected = deleteKeepData,
                        onClick = {
                            // Dispatch the action to toggle the flag in the ViewModel.
                            viewModel.dispatch(
                                InstallerViewAction.ToggleUninstallFlag(
                                    flag = UninstallFlags.DELETE_KEEP_DATA,
                                    enable = !deleteKeepData,
                                ),
                            )
                        },
                        label = stringResource(id = R.string.uninstall_keep_data),
                        icon = AppIcons.Save, // Using a "Save" icon for "Keep data"
                    )
                    Chip(
                        selected = deleteAllUsers,
                        onClick = {
                            // Dispatch the action to toggle the flag in the ViewModel.
                            viewModel.dispatch(
                                InstallerViewAction.ToggleUninstallFlag(
                                    flag = UninstallFlags.DELETE_ALL_USERS,
                                    enable = !deleteAllUsers,
                                ),
                            )
                        },
                        label = stringResource(id = R.string.uninstall_all_users),
                        icon = AppIcons.InstallForAllUsers, // Using a "Group" icon for "All users"
                    )
                    Chip(
                        selected = deleteSystemApp,
                        onClick = {
                            // Dispatch the action to toggle the flag in the ViewModel.
                            viewModel.dispatch(
                                InstallerViewAction.ToggleUninstallFlag(
                                    flag = UninstallFlags.DELETE_SYSTEM_APP,
                                    enable = !deleteSystemApp,
                                ),
                            )
                        },
                        label = stringResource(id = R.string.uninstall_delete_system_app),
                        icon = AppIcons.BugReport, // Using a "Warning" icon for "Delete system app"
                    )
                }
            }
        },
        buttons = dialogButtons(DialogParamsType.InstallerUninstallReady.id) {
            val dismiss = LocalDialogDismiss.current
            listOf(
                // Uninstall button triggers the uninstall action.
                DialogButton(stringResource(if (isArchived) R.string.uninstall_archive else R.string.uninstall)) {
                    viewModel.dispatch(InstallerViewAction.Uninstall)
                },
                // Cancel button closes the dialog.
                DialogButton(stringResource(R.string.cancel)) {
                    dismiss(InstallerViewAction.Close)
                },
            )
        },
    )
}
