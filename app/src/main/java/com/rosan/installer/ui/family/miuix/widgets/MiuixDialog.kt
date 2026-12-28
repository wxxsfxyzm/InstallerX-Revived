package com.rosan.installer.ui.family.miuix.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rosan.installer.R
import com.rosan.installer.domain.settings.model.preferences.GithubUpdateChannel
import com.rosan.installer.domain.settings.model.preferences.RootMode
import com.rosan.installer.ui.miuix.widgets.MiuixErrorMessageSheet
import com.rosan.installer.ui.theme.InstallerTheme
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * A dialog to confirm an action, dynamically showing specific errors or a generic message.
 *
 * @param showState A MutableState controlling the visibility of the dialog.
 * @param onDismiss Request to close the dialog.
 * @param onConfirm Request to perform the confirmation action (e.g., discard and exit).
 * @param errorMessages A list of specific error messages to display. If empty, a generic message is shown.
 */
@Composable
fun MiuixUnsavedChangesDialog(
    showState: MutableState<Boolean>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    errorMessages: List<String>,
) {
    val hasSpecificErrors = errorMessages.isNotEmpty()

    // Determine the title based on whether there are specific errors.
    val dialogTitle = if (hasSpecificErrors) {
        stringResource(R.string.config_dialog_title_invalid)
    } else {
        stringResource(R.string.config_dialog_title_unsaved_changes)
    }

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = dialogTitle,
        content = {
            // Reconstruct content: text body + action buttons
            Column {
                // Body content (errors or generic message)
                if (hasSpecificErrors) {
                    // If there are errors, display each one on a new line.
                    Column {
                        errorMessages.forEach { message ->
                            Text(
                                text = message,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                } else {
                    // Otherwise, show the generic unsaved changes message.
                    Text(
                        text = stringResource(R.string.config_dialog_message_unsaved_changes),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp)) // Add spacing before buttons

                // Button Row, aligned to the end.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Miuix TextButton for dismiss action
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                        text = stringResource(R.string.back),
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    // Miuix TextButton for confirm action with primary color styling
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm,
                        text = stringResource(R.string.discard), // Use text parameter directly
                        colors = ButtonDefaults.textButtonColorsPrimary(), // Apply primary color style
                    )
                }
            }
        },
    )
}

@Composable
fun MiuixUpdateDialog(showState: MutableState<Boolean>, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.get_update),
        content = {
            Column {
                Card(
                    modifier = Modifier.padding(bottom = 8.dp),
                    colors = CardColors(
                        color = MiuixTheme.colorScheme.secondaryVariant,
                        contentColor = MiuixTheme.colorScheme.onSurface,
                    ),
                ) {
                    BasicComponent(
                        title = "GitHub",
                        onClick = {
                            uriHandler.openUri("https://github.com/wxxsfxyzm/InstallerX-Revived/releases")
                            onDismiss()
                        },
                        endActions = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_link_icon),
                                contentDescription = null,
                            )
                        },
                    )
                    BasicComponent(
                        title = "Telegram",
                        onClick = {
                            uriHandler.openUri("https://t.me/installerx_revived")
                            onDismiss()
                        },
                        endActions = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_link_icon),
                                contentDescription = null,
                            )
                        },
                    )
                }
                TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss,
                    text = stringResource(R.string.cancel),
                )
            }
        },
    )
}

/**
 * A miuix-style dialog to confirm the uninstallation of an application.
 *
 * @param showState A MutableState controlling the visibility of the dialog.
 * @param onDismiss Request to close the dialog.
 * @param onConfirm Request to perform the uninstallation action.
 * @param keepData Indicates whether user data should be kept during uninstallation.
 */
@Composable
fun MiuixUninstallConfirmationDialog(
    showState: MutableState<Boolean>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    keepData: Boolean,
) {
    val title = stringResource(R.string.suggestion_uninstall_alert_dialog_confirm_action)
    val message = if (keepData) {
        stringResource(R.string.suggestion_uninstall_alert_dialog_confirm_uninstall_keep_data_message)
    } else {
        stringResource(R.string.suggestion_uninstall_alert_dialog_confirm_uninstall_no_data_message)
    }

    if (InstallerTheme.useMiuixOs4) {
        GlassDialog(
            show = showState.value,
            onDismissRequest = onDismiss,
            backdrop = null,
            title = title,
            summary = message,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.cancel), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive,
                ) {
                    Text(text = stringResource(R.string.confirm), style = MiuixTheme.textStyles.button)
                }
            }
        }
        return
    }

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = title,
        content = {
            Column {
                Text(
                    text = message,
                    color = MiuixTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                        text = stringResource(R.string.cancel),
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm,
                        text = stringResource(R.string.confirm),
                        colors = ButtonDefaults.textButtonColors(
                            color = MiuixTheme.colorScheme.errorContainer,
                            textColor = MiuixTheme.colorScheme.error,
                        ),
                    )
                }
            }
        },
    )
}

/**
 * A reusable SuperBottomSheet to display detailed information about an exception.
 *
 * @param showState A MutableState controlling the visibility of the sheet.
 * @param exception The exception to display.
 * @param onDismissRequest Callback invoked when the user wants to dismiss the sheet.
 * @param onRetry Callback invoked when the user clicks the "Retry" button. Can be null if retry is not applicable.
 * @param title The title of the sheet.
 */
@Composable
fun ErrorDisplaySheet(
    showState: MutableState<Boolean>,
    exception: Throwable,
    onDismissRequest: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    title: String,
) {
    MiuixErrorMessageSheet(
        show = showState.value,
        title = title,
        closeIcon = MiuixIcons.Symbol.Close1.toImageVector(),
        closeLabel = stringResource(R.string.close),
        closeContentDescription = stringResource(R.string.back),
        cancelLabel = stringResource(R.string.cancel),
        retryLabel = stringResource(R.string.retry),
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        onRetry = onRetry,
        errorContent = { modifier -> MiuixErrorTextBlock(error = exception, modifier = modifier) },
    )
}

/**
 * A dialog for selecting a root implementation before enabling a feature.
 *
 * @param showState MutableState to control the dialog's visibility.
 * @param onDismiss Callback for when the dialog is dismissed or cancel is clicked.
 * @param onConfirm Callback that provides the selected RootImplementation when confirm is clicked.
 */
@Composable
fun MiuixRootImplementationDialog(showState: MutableState<Boolean>, onDismiss: () -> Unit, onConfirm: (RootMode) -> Unit) {
    val rootModes = remember {
        listOf(
            RootMode.Magisk,
            RootMode.KernelSU,
            RootMode.APatch,
        )
    }
    val implementationNames = remember {
        mapOf(
            RootMode.Magisk to "Magisk",
            RootMode.KernelSU to "KernelSU",
            RootMode.APatch to "APatch",
        )
    }

    var selectedImpl by remember { mutableStateOf(rootModes.first()) }

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.lab_module_select_root_impl),
        insideMargin = DpSize(0.dp, 24.dp),
        content = {
            Column {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    rootModes.forEach { impl ->
                        val isSelected = selectedImpl == impl

                        SelectableRow(
                            text = implementationNames[impl] ?: impl.name,
                            isSelected = isSelected,
                            onClick = { selectedImpl = impl },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                        text = stringResource(R.string.cancel),
                    )
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onConfirm(selectedImpl)
                            onDismiss()
                        },
                        text = stringResource(R.string.confirm),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

@Composable
private fun SelectableRow(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val backgroundColor = if (isSelected) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent
    val contentColor = if (isSelected) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface
    val indicatorColor = if (isSelected) MiuixTheme.colorScheme.onTertiaryContainer else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(backgroundColor)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        @Suppress("DEPRECATION")
        Text(
            text = text,
            color = contentColor,
        )

        Icon(
            modifier = Modifier.size(20.dp),
            imageVector = MiuixIcons.Symbol.Ok.toImageVector(weight = SymbolWeights.Max),
            contentDescription = if (isSelected) "Selected" else null,
            tint = indicatorColor,
        )
    }
}

@Composable
fun MiuixUninstallPackageDialog(showState: MutableState<Boolean>, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val packageNameState = rememberTextFieldState()
    val packageName = packageNameState.text.toString()
    val isConfirmEnabled = packageName.isNotBlank()

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.uninstall_enter_package_name),
        content = {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    state = packageNameState,
                    label = stringResource(R.string.config_package_name),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.cancel),
                        onClick = onDismiss,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.confirm),
                        onClick = {
                            onConfirm(packageName)
                            packageNameState.clearText()
                        },
                        enabled = isConfirmEnabled,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

@Composable
fun MiuixGithubUpdateChannelSelectionDialog(
    showState: MutableState<Boolean>,
    currentSelection: GithubUpdateChannel,
    onDismiss: () -> Unit,
    onConfirm: (GithubUpdateChannel) -> Unit,
) {
    val channels = remember {
        listOf(
            GithubUpdateChannel.OFFICIAL,
            GithubUpdateChannel.PROXY_7ED,
            GithubUpdateChannel.CUSTOM,
        )
    }

    val channelNames = remember {
        mapOf(
            GithubUpdateChannel.OFFICIAL to R.string.lab_update_github_proxy_official,
            GithubUpdateChannel.PROXY_7ED to R.string.lab_update_github_proxy_7ed,
            GithubUpdateChannel.CUSTOM to R.string.lab_update_github_proxy_custom,
        )
    }

    var selectedChannel by remember { mutableStateOf(currentSelection) }

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.lab_update_github_proxy),
        insideMargin = DpSize(0.dp, 24.dp),
        content = {
            Column {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    channels.forEach { channel ->
                        val isSelected = selectedChannel == channel

                        SelectableRow(
                            text = stringResource(channelNames[channel]!!),
                            isSelected = isSelected,
                            onClick = { selectedChannel = channel },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                        text = stringResource(R.string.cancel),
                    )
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onConfirm(selectedChannel)
                            onDismiss()
                        },
                        text = stringResource(R.string.confirm),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

@Composable
fun MiuixCustomGithubProxyUrlDialog(
    showState: MutableState<Boolean>,
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val urlState = rememberTextFieldState(initialUrl)
    val url = urlState.text.toString()
    val isConfirmEnabled = url.isNotBlank()

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.lab_update_github_proxy_custom),
        content = {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    state = urlState,
                    label = "GHProxy URL",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.cancel),
                        onClick = onDismiss,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    @Suppress("DEPRECATION")
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.confirm),
                        onClick = {
                            onConfirm(url)
                            onDismiss()
                        },
                        enabled = isConfirmEnabled,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

@Composable
fun MiuixCustomAuthorizerDialog(
    showState: MutableState<Boolean>,
    initialAuthorizer: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val authorizerState = remember(initialAuthorizer) { TextFieldState(initialAuthorizer) }
    val authorizer = authorizerState.text.toString()

    WindowDialog(
        show = showState.value,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.config_authorizer_customize),
        content = {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    state = authorizerState,
                    label = stringResource(R.string.config_authorizer_customize),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.cancel),
                        onClick = onDismiss,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.confirm),
                        onClick = {
                            onConfirm(authorizer)
                            onDismiss()
                        },
                        enabled = authorizer.isNotBlank(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}
