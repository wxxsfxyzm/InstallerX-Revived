// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.family.miuix.installer.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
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
 * A glass sheet hosted by a transparent Scaffold in the activity window. The screen behind belongs to other apps and cannot be recorded, so the glass
 * sheet gets no backdrop and draws its opaque fill.
 *
 * With [translucent], the fill lets the window behind show through. Only pass true while the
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
    // Stay solid while the window blur fades in and out, so sharp content never shows through.
    val translucentAlpha = remember { Animatable(1f) }
    LaunchedEffect(translucent, show) {
        when {
            !translucent -> translucentAlpha.snapTo(1f)

            show -> translucentAlpha.animateTo(
                targetValue = TRANSLUCENT_SHEET_ALPHA,
                animationSpec = tween(durationMillis = 250, delayMillis = 200),
            )

            else -> translucentAlpha.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = 100))
        }
    }
    val containerColor by rememberUpdatedState(
        when {
            !translucent -> opaqueColor

            // The fixed light palette uses white for both popups and cards, so keep the gray sheet color.
            !isDynamicColor && !InstallerTheme.isDark -> opaqueColor.copy(alpha = translucentAlpha.value)

            // Same tint as the Miuix popup material.
            else -> MiuixTheme.colorScheme.surfaceContainer.copy(alpha = translucentAlpha.value)
        },
    )
    // Read outside the sheet: inside, a sheet without a backdrop switches its cards to an opaque fill.
    val cardColor by rememberUpdatedState(if (translucent) GlassCardDefaults.color() else Color.Unspecified)
    InstallerMiuixComponentHost(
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
}

@Composable
internal fun InstallerSheetCard(
    modifier: Modifier = Modifier,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = modifier,
        colors = GlassCardDefaults.colors(color = LocalSheetCardColor.current.takeOrElse { GlassCardDefaults.color() }),
        pressFeedbackType = pressFeedbackType,
        content = content,
    )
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
    GlassDialogButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        role = role.toGlassRole(),
        interactionSource = interactionSource,
        content = content,
    )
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
    GlassDialogButton(onClick = {}, modifier = modifier, enabled = false, colors = busyColors, content = content)
}

@Composable
internal fun InstallerSheetIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    // The sheet header supplies the size and the flat resting style.
    GlassIconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
    }
}

/** A header button that opens a glass menu above the sheet. */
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
    fun buttonColors(role: InstallerSheetButtonRole = InstallerSheetButtonRole.Normal): ButtonColors = GlassDialogButtonDefaults.buttonColors(role.toGlassRole())
}

private fun InstallerSheetButtonRole.toGlassRole(): GlassDialogButtonRole = when (this) {
    InstallerSheetButtonRole.Normal -> GlassDialogButtonRole.Normal
    InstallerSheetButtonRole.Primary -> GlassDialogButtonRole.Primary
    InstallerSheetButtonRole.Destructive -> GlassDialogButtonRole.Destructive
}
