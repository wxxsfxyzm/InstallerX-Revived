// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rosan.installer.R
import com.rosan.installer.ui.miuix.widgets.MiuixBlockingLoadingDialog
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A glass dialog over the current page. It renders in the Scaffold of [InstallerMiuixComponentHost] and samples the
 * host's page recording, or uses a solid fill when blur is off.
 */
@Composable
internal fun InstallerMiuixDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    summary: String? = null,
    insideMargin: DpSize = DpSize(24.dp, 24.dp),
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassDialog(
        show = show,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        backdrop = LocalMiuixComponentScope.current.pageBackdrop,
        title = title,
        summary = summary,
        insideMargin = insideMargin,
        content = content,
    )
}

/** The dismiss and confirm buttons of an [InstallerMiuixDialog]. */
@Composable
internal fun InstallerMiuixDialogActions(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = stringResource(R.string.cancel),
    confirmText: String = stringResource(R.string.confirm),
    confirmEnabled: Boolean = true,
    confirmRole: GlassDialogButtonRole = GlassDialogButtonRole.Primary,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InstallerMiuixDialogButton(text = dismissText, onClick = onDismiss, modifier = Modifier.weight(1f))
        InstallerMiuixDialogButton(
            text = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            enabled = confirmEnabled,
            role = confirmRole,
        )
    }
}

@Composable
internal fun InstallerMiuixDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
) {
    GlassDialogButton(onClick = onClick, modifier = modifier, enabled = enabled, role = role) {
        Text(text = text, style = MiuixTheme.textStyles.button)
    }
}

/** A glass card inside an [InstallerMiuixDialog]. */
@Composable
internal fun InstallerMiuixDialogCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // The solid dialog and the glass card are both white in the light theme, so tint the card there.
    val color = if (LocalMiuixComponentScope.current.pageBackdrop != null) {
        GlassCardDefaults.color()
    } else {
        GlassDialogButtonDefaults.buttonColors().color
    }
    GlassCard(modifier = modifier, colors = GlassCardDefaults.colors(color = color), content = content)
}

/** A glass bottom sheet over the current page; see [InstallerMiuixDialog] for its host and backdrop. */
@Composable
internal fun InstallerMiuixBottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    startAction: @Composable (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        backdrop = LocalMiuixComponentScope.current.pageBackdrop,
        title = title,
        startAction = startAction,
        insideMargin = insideMargin,
    ) {
        content()
    }
}

/** Closes the surrounding sheet with its exit animation. */
@Composable
internal fun InstallerMiuixSheetCloseButton(
    onDismissRequest: () -> Unit,
    icon: ImageVector = MiuixIcons.Symbol.Close.toImageVector(),
) {
    val dismissState = LocalDismissState.current
    GlassIconButton(onClick = { dismissState?.invoke() ?: onDismissRequest() }) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.close),
            modifier = Modifier.size(24.dp),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun InstallerMiuixLoadingDialog(visible: Boolean, text: String) {
    MiuixBlockingLoadingDialog(visible = visible, text = text, backdrop = LocalMiuixComponentScope.current.pageBackdrop)
}
