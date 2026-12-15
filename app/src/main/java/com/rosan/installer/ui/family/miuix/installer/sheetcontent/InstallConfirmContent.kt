// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.installer.sheetcontent

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rosan.installer.R
import com.rosan.installer.domain.session.model.ConfirmationRequestType
import com.rosan.installer.ui.feature.installer.InstallerStage
import com.rosan.installer.ui.feature.installer.InstallerViewModel
import com.rosan.installer.ui.miuix.widgets.MiuixInstallerTipCard
import com.rosan.installer.ui.util.isGestureNavigation
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor

@Composable
fun InstallConfirmContent(
    viewModel: InstallerViewModel,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sessionInfo = uiState.stage as? InstallerStage.InstallConfirm ?: return

    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
            ) {
                if (sessionInfo.appIcon != null) {
                    Image(
                        bitmap = sessionInfo.appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(20.dp)),
                    )
                } else {
                    // Placeholder if icon is missing
                    Spacer(modifier = Modifier.size(86.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = sessionInfo.appLabel.toString(),
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        item {
            val tipMessage = when {
                sessionInfo.requestType == ConfirmationRequestType.PRE_APPROVAL -> {
                    val initiator = sessionInfo.sourceAppLabel ?: stringResource(R.string.installer_label_unknown)
                    stringResource(R.string.install_confirm_pre_approval_tip, initiator)
                }

                sessionInfo.requestType == ConfirmationRequestType.PERMISSIONS -> {
                    val initiator = sessionInfo.sourceAppLabel ?: stringResource(R.string.installer_label_unknown)
                    stringResource(R.string.install_confirm_permissions_tip, initiator)
                }

                sessionInfo.isOwnershipConflict -> {
                    val owner = sessionInfo.sourceAppLabel ?: stringResource(R.string.installer_label_unknown)
                    stringResource(R.string.install_confirm_question_update_owner_reminder, owner)
                }

                !sessionInfo.isSelfSession -> {
                    val initiator = sessionInfo.sourceAppLabel ?: stringResource(R.string.installer_label_unknown)
                    stringResource(R.string.install_confirm_external_request_tip, initiator)
                }

                else -> stringResource(R.string.installer_prepare_type_unknown_confirm)
            }

            MiuixInstallerTipCard(tipMessage)
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 24.dp, bottom = if (isGestureNavigation()) 24.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onCancel,
                    enabled = !uiState.isConfirmationSubmitting,
                    text = stringResource(R.string.cancel),
                    colors = ButtonDefaults.textButtonColors(
                        color = if (isDynamicColor) MiuixTheme.colorScheme.secondaryContainerVariant else MiuixTheme.colorScheme.secondaryVariant,
                        textColor = if (isDynamicColor) MiuixTheme.colorScheme.onSecondaryContainerVariant else MiuixTheme.colorScheme.onSecondaryVariant,
                    ),
                    modifier = Modifier.weight(1f),
                )

                val confirmText = if (sessionInfo.isOwnershipConflict) {
                    stringResource(R.string.install_anyway)
                } else if (sessionInfo.requestType == ConfirmationRequestType.PRE_APPROVAL) {
                    stringResource(R.string.pre_approve)
                } else {
                    stringResource(R.string.confirm)
                }

                TextButton(
                    onClick = onConfirm,
                    enabled = !uiState.isConfirmationSubmitting,
                    text = confirmText,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
