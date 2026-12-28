// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.installer.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.rosan.installer.ui.family.miuix.widgets.InstallerMiuixComponentHost
import com.rosan.installer.ui.theme.InstallerTheme
import com.rosan.installer.ui.theme.miuixSheetCardColors
import com.rosan.installer.ui.theme.miuixSheetColorDark
import com.rosan.installer.ui.theme.miuixSheetColorLight
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.window.WindowBottomSheet

/**
 * Fill strength of a translucent sheet. Higher than the 0.72 tint of the Miuix popup material, because
 * system window blur lacks the layers that mute the colors behind that tint.
 */
private const val TRANSLUCENT_SHEET_ALPHA = 0.85f

/** Card fill for a translucent sheet, or [Color.Unspecified] to keep the glass default. */
private val LocalSheetCardColor = compositionLocalOf { Color.Unspecified }

internal enum class InstallerSheetButtonRole {
    Normal,
    Primary,
    Destructive,
}

/**
 * The bottom sheet that hosts every installer stage.
 *
 * OS3 uses a sheet in its own window. OS4 uses a glass sheet hosted by a transparent Scaffold in the
 * activity window. The screen behind belongs to other apps and cannot be recorded, so the glass
 * sheet gets no backdrop and draws its opaque fill.
 *
 * With [translucent], the OS4 fill lets the window behind show through. Only pass true while the
 * system blurs that window, otherwise the text behind stays readable.
 */
@Composable
internal fun InstallerSheet(
    show: Boolean,
    title: String?,
    allowDismiss: Boolean,
    translucent: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
    startAction: @Composable () -> Unit,
    endAction: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (InstallerTheme.useMiuixOs4) {
        // Read these as state inside the Scaffold. Captured values change its content lambda, which is
        // then recomposed during measure and leaves the popup host one update behind.
        val currentShow by rememberUpdatedState(show)
        val currentTitle by rememberUpdatedState(title)
        val currentAllowDismiss by rememberUpdatedState(allowDismiss)
        val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
        val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
        val currentStartAction by rememberUpdatedState(startAction)
        val currentEndAction by rememberUpdatedState(endAction)
        val currentContent by rememberUpdatedState(content)
        val opaqueColor = GlassBottomSheetDefaults.containerColor()
        val containerColor by rememberUpdatedState(
            when {
                !translucent -> opaqueColor

                // The fixed light palette uses white for both popups and cards, so keep the gray sheet color.
                !isDynamicColor && !InstallerTheme.isDark -> opaqueColor.copy(alpha = TRANSLUCENT_SHEET_ALPHA)

                // Same tint as the Miuix popup material.
                else -> MiuixTheme.colorScheme.surfaceContainer.copy(alpha = TRANSLUCENT_SHEET_ALPHA)
            },
        )
        // Read outside the sheet: inside, a sheet without a backdrop switches its cards to an opaque fill.
        val cardColor by rememberUpdatedState(if (translucent) GlassCardDefaults.color() else Color.Unspecified)
        InstallerMiuixComponentHost(
            useOs4 = true,
            useBlur = false,
            containerColor = Color.Transparent,
        ) {
            GlassBottomSheet(
                show = currentShow,
                backdrop = null,
                title = currentTitle,
                startAction = { currentStartAction() },
                endAction = { currentEndAction() },
                allowDismiss = currentAllowDismiss,
                insideMargin = DpSize(12.dp, 16.dp),
                containerColor = containerColor,
                onDismissRequest = { currentOnDismissRequest() },
                onDismissFinished = { currentOnDismissFinished() },
            ) {
                CompositionLocalProvider(LocalSheetCardColor provides cardColor) {
                    currentContent()
                }
            }
        }
    } else {
        WindowBottomSheet(
            show = show,
            backgroundColor = when {
                isDynamicColor -> MiuixTheme.colorScheme.surfaceContainerHigh
                InstallerTheme.isDark -> miuixSheetColorDark
                else -> miuixSheetColorLight
            },
            title = title,
            startAction = startAction,
            endAction = endAction,
            allowDismiss = allowDismiss,
            insideMargin = DpSize(16.dp, 16.dp),
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            content = content,
        )
    }
}

@Composable
internal fun InstallerSheetCard(
    modifier: Modifier = Modifier,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (InstallerTheme.useMiuixOs4) {
        GlassCard(
            modifier = modifier,
            colors = GlassCardDefaults.colors(color = LocalSheetCardColor.current.takeOrElse { GlassCardDefaults.color() }),
            pressFeedbackType = pressFeedbackType,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            colors = miuixSheetCardColors(),
            pressFeedbackType = pressFeedbackType,
            content = content,
        )
    }
}

@Composable
internal fun InstallerSheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: InstallerSheetButtonRole = InstallerSheetButtonRole.Normal,
    interactionSource: MutableInteractionSource? = null,
) {
    InstallerSheetButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        role = role,
        interactionSource = interactionSource,
    ) {
        Text(text = text, style = MiuixTheme.textStyles.button)
    }
}

@Composable
internal fun InstallerSheetButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: InstallerSheetButtonRole = InstallerSheetButtonRole.Normal,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (InstallerTheme.useMiuixOs4) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = role.toGlassRole(),
            interactionSource = interactionSource,
            content = content,
        )
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = InstallerSheetDefaults.buttonColors(role),
            interactionSource = interactionSource,
            content = content,
        )
    }
}

/** A disabled button that reports ongoing work without looking unavailable. */
@Composable
internal fun InstallerSheetBusyButton(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val colors = InstallerSheetDefaults.buttonColors(InstallerSheetButtonRole.Normal)
    val busyColors = ButtonColors(
        color = colors.color,
        disabledColor = colors.color,
        contentColor = colors.contentColor,
        disabledContentColor = colors.contentColor,
    )
    if (InstallerTheme.useMiuixOs4) {
        GlassDialogButton(onClick = {}, modifier = modifier, enabled = false, colors = busyColors, content = content)
    } else {
        Button(onClick = {}, modifier = modifier, enabled = false, colors = busyColors, content = content)
    }
}

@Composable
internal fun InstallerSheetIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    holdDownState: Boolean = false,
) {
    if (InstallerTheme.useMiuixOs4) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
            size = GlassBottomSheetDefaults.ButtonSize,
            fill = GlassBottomSheetDefaults.buttonFill(),
            stroke = GlassBottomSheetDefaults.buttonStroke(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    } else {
        IconButton(onClick = onClick, modifier = modifier, holdDownState = holdDownState) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}

/** An OS4 header button that opens a glass menu above the sheet. */
@Composable
internal fun InstallerSheetGlassMenuButton(
    icon: ImageVector,
    contentDescription: String,
    items: List<DropdownItem>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    // Keeps the popup composed until its exit animation finishes.
    val mounted: MutableState<Boolean> = remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

    InstallerSheetIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = {
            mounted.value = true
            expanded = true
        },
        modifier = modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() },
    )

    if (!mounted.value) return
    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                entry = remember(items) { DropdownEntry(items) },
                show = expanded,
                onDismissRequest = { expanded = false },
                anchorBounds = anchorBounds,
                backdrop = null,
                onDismissFinished = { mounted.value = false },
            )
        }
    }
}

internal object InstallerSheetDefaults {
    @Composable
    fun buttonColors(role: InstallerSheetButtonRole = InstallerSheetButtonRole.Normal): ButtonColors {
        if (InstallerTheme.useMiuixOs4) return GlassDialogButtonDefaults.buttonColors(role.toGlassRole())
        if (role == InstallerSheetButtonRole.Primary) return ButtonDefaults.buttonColorsPrimary()

        val scheme = MiuixTheme.colorScheme
        val contentColor = when {
            role == InstallerSheetButtonRole.Destructive -> MaterialTheme.colorScheme.error
            isDynamicColor -> scheme.onSecondaryContainerVariant
            else -> scheme.onSecondaryVariant
        }
        return ButtonDefaults.buttonColors(
            color = if (isDynamicColor) scheme.secondaryContainerVariant else scheme.secondaryVariant,
            contentColor = contentColor,
        )
    }
}

private fun InstallerSheetButtonRole.toGlassRole(): GlassDialogButtonRole = when (this) {
    InstallerSheetButtonRole.Normal -> GlassDialogButtonRole.Normal
    InstallerSheetButtonRole.Primary -> GlassDialogButtonRole.Primary
    InstallerSheetButtonRole.Destructive -> GlassDialogButtonRole.Destructive
}
