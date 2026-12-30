package com.rosan.installer.ui.miuix.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A glass sheet for error details. Requires a Miuix `Scaffold` ancestor to host it.
 *
 * @param backdrop Page recording behind the sheet; `null` uses a solid fill.
 */
@Composable
fun MiuixErrorMessageSheet(
    show: Boolean,
    title: String,
    closeIcon: ImageVector,
    closeLabel: String,
    cancelLabel: String,
    retryLabel: String,
    onDismissRequest: () -> Unit,
    closeContentDescription: String = closeLabel,
    onDismissFinished: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    backdrop: Backdrop? = null,
    errorContent: @Composable (Modifier) -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        title = title,
        startAction = {
            val dismissState = LocalDismissState.current
            GlassIconButton(onClick = { dismissState?.invoke() ?: onDismissRequest() }) {
                Icon(
                    imageVector = closeIcon,
                    contentDescription = closeContentDescription,
                    modifier = Modifier.size(24.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        val dismissState = LocalDismissState.current
        val dismissSheet = { dismissState?.invoke() ?: onDismissRequest() }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            errorContent(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onRetry != null) {
                    GlassDialogButton(onClick = dismissSheet, modifier = Modifier.weight(1f)) {
                        Text(text = cancelLabel, style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = onRetry,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text(text = retryLabel, style = MiuixTheme.textStyles.button)
                    }
                } else {
                    GlassDialogButton(onClick = dismissSheet, modifier = Modifier.fillMaxWidth()) {
                        Text(text = closeLabel, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
