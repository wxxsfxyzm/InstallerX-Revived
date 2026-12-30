// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2023-2026 iamr0s, InstallerX Revived contributors
package com.rosan.installer.ui.family.md3.installer.dialog.inner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.engine.model.install.InstallPhase
import com.rosan.installer.ui.family.md3.installer.dialog.DialogButton
import com.rosan.installer.ui.family.md3.installer.dialog.DialogInnerParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParams
import com.rosan.installer.ui.family.md3.installer.dialog.DialogParamsType
import com.rosan.installer.ui.family.md3.installer.dialog.LocalDialogDismiss
import com.rosan.installer.ui.family.md3.installer.dialog.dialogButtons
import com.rosan.installer.ui.feature.installer.InstallerStage
import com.rosan.installer.ui.feature.installer.InstallerViewAction
import com.rosan.installer.ui.feature.installer.InstallerViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun installingDialog(viewModel: InstallerViewModel): DialogParams {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val stage = uiState.stage

    val installingStage = stage as? InstallerStage.Installing

    // Call InstallInfoDialog for base structure (icon, title, subtitle with new version)
    val baseParams = installInfoDialog(
        viewModel = viewModel,
        onTitleExtraClick = {},
    )

    // Override text and buttons
    return baseParams.copy(
        text = DialogInnerParams(
            DialogParamsType.InstallerInstalling.id,
        ) {
            Column {
                if (installingStage != null) {
                    val statusText = if (installingStage.total > 1) {
                        stringResource(
                            R.string.installing_progress_text,
                            installingStage.appLabel ?: "Unknown",
                            installingStage.current,
                            installingStage.total,
                        )
                    } else {
                        stringResource(
                            when (installingStage.phase) {
                                InstallPhase.WRITING -> R.string.installer_writing
                                InstallPhase.INSTALLING -> R.string.installer_installing
                            },
                        )
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
                // --- M3E ---
                val determinateProgress = installingStage?.let { installing ->
                    installing.progress.takeIf { progress ->
                        progress > 0f &&
                            (installing.total > 1 || installing.phase == InstallPhase.WRITING)
                    }
                }
                if (determinateProgress != null) {
                    val animatedProgress by animateFloatAsState(
                        targetValue = determinateProgress,
                        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                        label = "ProgressBarAnimation",
                    )
                    LinearWavyProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                    )
                } else {
                    // A single install can keep running after all bytes have been staged. Show an
                    // indeterminate indicator while PackageInstaller verifies and commits it.
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        amplitude = 0f, // not wavy
                    )
                }
            }
        },
        buttons = dialogButtons(DialogParamsType.ButtonsCancel.id) {
            val dismiss = LocalDialogDismiss.current
            // Provides a button to move to background
            listOf(
                DialogButton(stringResource(R.string.installer_move_to_background)) {
                    dismiss(InstallerViewAction.Background)
                },
            )
        },
    )
}
