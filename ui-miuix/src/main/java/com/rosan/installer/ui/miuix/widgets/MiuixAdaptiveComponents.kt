// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 InstallerX Revived contributors
package com.rosan.installer.ui.miuix.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.rosan.installer.ui.miuix.theme.getMiuixAppBarColor
import com.rosan.installer.ui.miuix.theme.installerMiuixBlurEffect
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.preference.WindowSpinnerPreference
import top.yukonga.miuix.kmp.utils.overScrollVertical

/**
 * Extra draw-phase title opacity for glass top bars, supplied by chrome that covers the title,
 * such as a collapsed glass navigation rail.
 */
val LocalMiuixTopAppBarTitleAlpha = staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Start space covered by floating chrome over a full-width page, such as an expanded glass
 * navigation rail. Read during layout so the page stays full width for backdrop sampling.
 */
val LocalMiuixPageStartOverlay = staticCompositionLocalOf<() -> Dp> { { 0.dp } }

/** Scaffold content insets: platform safe areas plus [LocalMiuixPageStartOverlay]. */
@Composable
fun rememberMiuixPageContentInsets(): WindowInsets {
    val safeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val overlayStart = LocalMiuixPageStartOverlay.current
    return remember(safeInsets, overlayStart) {
        safeInsets.add(PageStartOverlayInsets(overlayStart))
    }
}

/** Shifts top bar foreground content past [LocalMiuixPageStartOverlay]; the band stays full width. */
@Composable
private fun Modifier.miuixPageStartOverlayPadding(): Modifier {
    val overlayStart = LocalMiuixPageStartOverlay.current
    return layout { measurable, constraints ->
        val start = overlayStart().roundToPx().coerceIn(0, constraints.maxWidth)
        val placeable = measurable.measure(constraints.offset(horizontal = -start))
        layout(placeable.width + start, placeable.height) { placeable.placeRelative(start, 0) }
    }
}

private class PageStartOverlayInsets(private val overlayStart: () -> Dp) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int = if (layoutDirection == LayoutDirection.Ltr) with(density) { overlayStart().roundToPx() } else 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = if (layoutDirection == LayoutDirection.Rtl) with(density) { overlayStart().roundToPx() } else 0

    override fun getTop(density: Density): Int = 0

    override fun getBottom(density: Density): Int = 0
}

@Composable
fun MiuixAdaptiveTopAppBar(
    title: String,
    useGlass: Boolean,
    isDark: Boolean,
    isContentScrolled: Boolean? = null,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    scrollBehavior: ScrollBehavior? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    if (useGlass) {
        val hasContentScroll by remember(scrollBehavior) {
            computedStateOf { (scrollBehavior?.state?.contentOffset ?: 0f) < -1f }
        }
        val windowInfo = LocalWindowInfo.current
        val density = LocalDensity.current
        val isWide by remember(windowInfo, density) {
            computedStateOf {
                val windowSize = windowInfo.containerSize
                with(density) {
                    val width = windowSize.width.toDp()
                    val height = windowSize.height.toDp()
                    width >= 840.dp || (width >= 600.dp && height < width * 1.2f)
                }
            }
        }
        GlassTopAppBar(
            title = title,
            isContentScrolled = isContentScrolled ?: hasContentScroll,
            modifier = modifier,
            contentModifier = Modifier.miuixPageStartOverlayPadding(),
            expandable = !isWide,
            progressiveBlur = backdrop != null,
            backdrop = backdrop,
            style = GlassDefaults.style(isDark),
            scrollBehavior = scrollBehavior,
            titleAlpha = LocalMiuixTopAppBarTitleAlpha.current,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier.installerMiuixBlurEffect(backdrop),
            color = backdrop.getMiuixAppBarColor(),
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

@Composable
fun Modifier.miuixTopBarScroll(scrollBehavior: ScrollBehavior, reportOverscroll: Boolean): Modifier {
    val state = scrollBehavior.state
    val onOffsetChanged: ((Float) -> Unit)? = if (reportOverscroll) {
        remember(state) { { offset: Float -> state.overscrollOffset = offset } }
    } else {
        null
    }
    return this
        .overScrollVertical(onOffsetChanged = onOffsetChanged)
        .nestedScroll(scrollBehavior.nestedScrollConnection)
}

@Composable
fun rememberMiuixPopupBackdropActive(show: Boolean): Boolean {
    var active by remember { mutableStateOf(show) }
    LaunchedEffect(show) {
        if (show) {
            active = true
        } else if (active) {
            // The public popup APIs have no dismissal-complete callback. Use the example's exit interval.
            delay(350)
            active = false
        }
    }
    return show || active
}

/** Fixed sampling viewport: overscroll moves inside this layer, while bars and popups stay outside. */
@Composable
fun InstallerMiuixBackdropSurface(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier)) {
        content()
    }
}

/** Retains the existing spinner for OS3 and for options Glass cannot represent. */
@Composable
fun MiuixAdaptiveSpinnerPreference(
    items: List<DropdownItem>,
    selectedIndex: Int,
    title: String,
    useGlass: Boolean,
    isDark: Boolean,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    renderInRootScaffold: Boolean = true,
    summary: String? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    insideMargin: PaddingValues = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.InsideMargin,
) {
    val plainOptions = items.all {
        it.enabled && it.icon == null && it.summary == null && it.children.isNullOrEmpty()
    }
    if (useGlass && plainOptions) {
        GlassDropdownPreference(
            onSelectedIndexChange = { index ->
                onSelectedIndexChange(index)
                items[index].onClick?.invoke()
            },
            items = items.map { it.text },
            selectedIndex = selectedIndex,
            title = title,
            backdrop = backdrop,
            visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDark)),
            modifier = modifier,
            enabled = enabled,
            showValue = showValue,
            insideMargin = insideMargin,
            renderInRootScaffold = renderInRootScaffold,
            summary = summary,
        )
    } else {
        WindowSpinnerPreference(
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
            showValue = showValue,
            insideMargin = insideMargin,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}
