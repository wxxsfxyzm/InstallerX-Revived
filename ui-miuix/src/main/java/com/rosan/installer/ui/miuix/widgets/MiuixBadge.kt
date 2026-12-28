// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2025-2026 InstallerX Revived contributors
package com.rosan.installer.ui.miuix.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rosan.installer.ui.core.widgets.chip.NoticeModel
import com.rosan.installer.ui.core.widgets.chip.resolveLiveNotice
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MiuixBadge(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MiuixTheme.colorScheme.primary,
    containerColor: Color = MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
) {
    Surface(
        // Set a minimum height to eliminate visual differences between languages
        modifier = modifier.defaultMinSize(minHeight = 24.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = textColor,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                // Remove default font padding for accurate vertical centering
                style = MiuixTheme.textStyles.body2.copy(
                    platformStyle = PlatformTextStyle(
                        includeFontPadding = false,
                    ),
                ),
            )
        }
    }
}

/**
 * Chips that open a dialog with the full notice when clicked.
 *
 * @param useGlass Shows the OS4 glass dialog. It needs a Miuix Scaffold in the same window as its host.
 */
@Composable
fun MiuixInfoChipGroup(
    modifier: Modifier = Modifier,
    notices: List<NoticeModel>,
    confirmLabel: String,
    useGlass: Boolean = false,
) {
    var selectedNotice by remember { mutableStateOf<NoticeModel?>(null) }
    val showDialog = remember { mutableStateOf(false) }
    val liveNotice = notices.resolveLiveNotice(selectedNotice)

    LaunchedEffect(liveNotice, selectedNotice) {
        if (selectedNotice != null && liveNotice == null) {
            showDialog.value = false
            selectedNotice = null
        }
    }

    if (notices.isEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        return
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        notices.forEach { item ->
            MiuixBadge(
                text = item.shortLabel,
                textColor = item.color,
                containerColor = item.color.copy(alpha = 0.2f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        selectedNotice = item
                        showDialog.value = true
                    },
            )
        }
    }

    if (liveNotice != null) {
        val onDismissRequest = { showDialog.value = false }
        val onDismissFinished = { selectedNotice = null }

        if (useGlass) {
            GlassDialog(
                show = showDialog.value,
                backdrop = null,
                title = liveNotice.shortLabel,
                titleColor = liveNotice.color,
                onDismissRequest = onDismissRequest,
                onDismissFinished = onDismissFinished,
            ) {
                NoticeDialogContent(liveNotice.fullDescription) {
                    GlassDialogButton(onClick = onDismissRequest, modifier = Modifier.fillMaxWidth()) {
                        Text(text = confirmLabel, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        } else {
            WindowDialog(
                show = showDialog.value,
                title = liveNotice.shortLabel,
                titleColor = liveNotice.color,
                onDismissRequest = onDismissRequest,
                onDismissFinished = onDismissFinished,
            ) {
                NoticeDialogContent(liveNotice.fullDescription) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        text = confirmLabel,
                        onClick = onDismissRequest,
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticeDialogContent(description: String, confirmButton: @Composable () -> Unit) {
    Column {
        SelectionContainer(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = description,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        confirmButton()
    }
}
